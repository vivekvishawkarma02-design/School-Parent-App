package com.example.parent

import com.example.parent.data.DataSourceProvider
import com.example.parent.data.FakeParentDataSource
import com.example.parent.data.FirestoreParentDataSource
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeParentDataSourceTest {

    private val dataSource = FakeParentDataSource()

    @Test
    fun `children returns multiple demo children with complete summary shape`() = runTest {
        val children = dataSource.children()
        assertTrue(children.size >= 2)
        children.forEach { summary ->
            assertTrue(summary.child.id.isNotBlank())
            assertTrue(summary.child.isDemo)
            assertTrue(summary.attendanceSummary.days.isNotEmpty())
            assertTrue(summary.feesSummary.receipts.isNotEmpty())
            assertTrue(summary.latestNotices.isNotEmpty())
            assertTrue(summary.results.isNotEmpty())
            assertTrue(summary.upcomingEvent.titleEn.isNotBlank())
        }
    }

    @Test
    fun `attendance returns calendar days and valid percentage for requested month`() = runTest {
        val dec = dataSource.attendance("child_1", "2026-12")
        assertEquals("2026-12", dec.monthKey)
        assertEquals(31, dec.days.size)
        assertTrue(dec.percentage in 1..100)

        val nov = dataSource.attendance("child_1", "2026-11")
        assertEquals("2026-11", nov.monthKey)
        assertEquals(30, nov.days.size)
    }

    @Test
    fun `fees returns pending amount and non-empty paid receipts`() = runTest {
        val fees = dataSource.fees("child_1")
        assertTrue(fees.pendingAmountInr > 0)
        assertTrue(fees.paidTotalInr > 0)
        assertTrue(fees.receipts.all { it.isPaid && it.receiptId.isNotBlank() })
    }

    @Test
    fun `results returns exam marks cards with subject scores`() = runTest {
        val results = dataSource.results("child_1")
        assertTrue(results.isNotEmpty())
        results.forEach { exam ->
            assertTrue(exam.subjects.isNotEmpty())
            assertTrue(exam.percentage in 0.0..100.0)
        }
    }

    @Test
    fun `notices and diary return non-empty demo entries`() = runTest {
        val notices = dataSource.notices("child_1")
        val diary = dataSource.diary("child_1")
        assertTrue(notices.isNotEmpty())
        assertTrue(diary.isNotEmpty())
        assertTrue(diary.all { it.dueDate.isNotBlank() })
    }

    @Test
    fun `firestore data source stub returns empty lists without crashing`() = runTest {
        val stub = FirestoreParentDataSource()
        assertTrue(stub.children().isEmpty())
        assertTrue(stub.results("child_1").isEmpty())
        assertTrue(stub.notices("child_1").isEmpty())
        assertTrue(stub.diary("child_1").isEmpty())
    }

    @Test
    fun `data source provider switches between fake and firestore implementations`() {
        val fake = DataSourceProvider.create(useFirestore = false)
        val firestore = DataSourceProvider.create(useFirestore = true)
        assertTrue(fake is FakeParentDataSource)
        assertTrue(firestore is FirestoreParentDataSource)
        assertFalse(fake === firestore)
    }

    @Test
    fun `debugDataMode EMPTY returns empty collections across all endpoints`() = runTest {
        val ds = FakeParentDataSource()
        ds.debugDataMode = com.example.parent.model.DemoDataMode.EMPTY

        assertTrue(ds.children().isEmpty())
        assertTrue(ds.attendance("child_1", "2026-12").days.isEmpty())
        assertTrue(ds.fees("child_1").receipts.isEmpty())
        assertTrue(ds.results("child_1").isEmpty())
        assertTrue(ds.notices("child_1").isEmpty())
        assertTrue(ds.diary("child_1").isEmpty())
    }

    @Test
    fun `debugDataMode ERROR throws simulated exception on data fetches`() = runTest {
        val ds = FakeParentDataSource()
        ds.debugDataMode = com.example.parent.model.DemoDataMode.ERROR

        val outcome = runCatching { ds.children() }
        assertTrue(outcome.isFailure)
    }
}
