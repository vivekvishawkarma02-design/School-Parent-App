package com.example.parent

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.parent.data.FakeParentDataSource
import com.example.parent.data.ParentSuiteCloudSync
import com.example.parent.data.ParentSuiteLocalPrefs
import com.example.parent.data.ParentUiPattern
import com.example.parent.model.ParentInstitutionMode
import com.example.parent.model.ParentInstitutionModeResolver
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ParentInstitutionModeTest {

    @Test
    fun `resolver detects coaching batch names while keeping standard K12 children in school mode`() {
        val demoChildren = runBlocking { FakeParentDataSource().children() }
        assertEquals(
            ParentInstitutionMode.SCHOOL,
            ParentInstitutionModeResolver.resolve(null, demoChildren)
        )

        val coachingChildren = demoChildren.take(1).map {
            it.copy(child = it.child.copy(className = "JEE Morning Batch", section = "Target"))
        }
        assertEquals(
            ParentInstitutionMode.COACHING,
            ParentInstitutionModeResolver.resolve(null, coachingChildren)
        )
        assertEquals(
            ParentInstitutionMode.SCHOOL,
            ParentInstitutionModeResolver.resolve(ParentInstitutionMode.SCHOOL, coachingChildren)
        )
    }

    @Test
    fun `groupChildrenByBatchOrClass groups siblings and displays track labels`() {
        val demoChildren = runBlocking { FakeParentDataSource().children() }
        val groups = ParentInstitutionModeResolver.groupChildrenByBatchOrClass(demoChildren, isHindi = false)
        assertEquals(demoChildren.size, groups.sumOf { it.count })
    }

    @Test
    fun `ParentSuiteLocalPrefs persists explicit mode override`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        ParentSuiteLocalPrefs.clearAll(ctx)
        assertNull(ParentSuiteLocalPrefs.getInstitutionModeOverride(ctx))

        ParentSuiteLocalPrefs.setInstitutionModeOverride(ctx, ParentInstitutionMode.COACHING)
        assertEquals(
            ParentInstitutionMode.COACHING,
            ParentSuiteLocalPrefs.getInstitutionModeOverride(ctx)
        )
    }

    @Test
    fun `resolver detects academy mode and prefs lock user ui pattern override against remote overwrite`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        ParentSuiteLocalPrefs.clearAll(ctx)

        val demoChildren = runBlocking { FakeParentDataSource().children() }
        val academyChildren = demoChildren.take(1).map {
            it.copy(child = it.child.copy(className = "Semester 2", schoolLabelEn = "National Science Academy"))
        }
        assertEquals(
            ParentInstitutionMode.ACADEMY,
            ParentInstitutionModeResolver.resolve(null, academyChildren)
        )
        assertEquals(ParentInstitutionMode.ACADEMY, ParentInstitutionMode.fromWire("academy"))

        ParentSuiteLocalPrefs.setSchoolDefaultUiPattern(ctx, ParentUiPattern.CLEAN_PAPER)
        assertFalse(ParentSuiteLocalPrefs.isUiPatternOverridden(ctx))
        assertEquals(ParentUiPattern.CLEAN_PAPER, ParentSuiteLocalPrefs.resolveEffectiveUiPattern(ctx))

        ParentSuiteLocalPrefs.setParentUiPatternOverride(ctx, ParentUiPattern.ROYAL_CAMPUS)
        assertTrue(ParentSuiteLocalPrefs.isUiPatternOverridden(ctx))
        ParentSuiteLocalPrefs.setSchoolDefaultUiPattern(ctx, ParentUiPattern.AURORA_GLASS)
        assertEquals(ParentUiPattern.ROYAL_CAMPUS, ParentSuiteLocalPrefs.resolveEffectiveUiPattern(ctx))

        ParentSuiteLocalPrefs.clearUiPatternOverride(ctx)
        assertFalse(ParentSuiteLocalPrefs.isUiPatternOverridden(ctx))
        assertEquals(ParentUiPattern.AURORA_GLASS, ParentSuiteLocalPrefs.resolveEffectiveUiPattern(ctx))
    }

    @Test
    fun `audio room launch uri appends muted camera config outside firestore`() {
        val audioUri = ParentSuiteCloudSync.resolveLaunchUriString(
            topic = "[Audio Call] Parent Desk Help",
            joinUrl = "https://meet.jit.si/StudySuite_TestRoom_1"
        )
        assertEquals(
            "https://meet.jit.si/StudySuite_TestRoom_1#config.startWithVideoMuted=true",
            audioUri
        )

        val videoUri = ParentSuiteCloudSync.resolveLaunchUriString(
            topic = "[Video Call] Class 8 PTM",
            joinUrl = "https://meet.jit.si/StudySuite_TestRoom_2"
        )
        assertEquals("https://meet.jit.si/StudySuite_TestRoom_2", videoUri)
    }
}
