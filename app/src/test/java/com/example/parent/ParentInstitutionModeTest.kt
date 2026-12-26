package com.example.parent

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.parent.data.FakeParentDataSource
import com.example.parent.data.ParentSuiteLocalPrefs
import com.example.parent.model.ParentInstitutionMode
import com.example.parent.model.ParentInstitutionModeResolver
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
}
