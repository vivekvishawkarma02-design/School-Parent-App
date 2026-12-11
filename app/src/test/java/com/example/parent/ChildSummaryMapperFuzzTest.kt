package com.example.parent

import com.example.parent.data.ChildSummaryMapper
import kotlin.random.Random
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Fixed-seed randomized fuzz harness testing 600 malformed/chaotic Firestore map payloads
 * against [ChildSummaryMapper.map] to guarantee zero crashes, zero NaN/Infinity propagation,
 * zero negative money amounts, and strict list bounds.
 */
class ChildSummaryMapperFuzzTest {

    @Test
    fun `600 fixed-seed garbage payloads never crash mapper or produce NaN Infinite or negative money`() {
        val rng = Random(20261211L)
        val fixedNowMs = 1_765_500_000_000L

        repeat(600) { iteration ->
            val payload = generateChaosPayload(rng, iteration)
            val result = ChildSummaryMapper.map(
                data = payload,
                documentId = if (rng.nextBoolean()) "" else "fuzz_doc_$iteration",
                documentPath = if (rng.nextBoolean()) "" else "organisations/org_$iteration/childSummaries/doc_$iteration",
                nowMs = fixedNowMs,
            )

            if (result is ChildSummaryMapper.MapResult.Success) {
                val summary = result.summary

                // Attendance invariants
                assertTrue(summary.attendanceSummary.percentage in 0..100)
                assertTrue(summary.attendanceSummary.presentCount >= 0)
                assertTrue(summary.attendanceSummary.absentCount >= 0)
                assertTrue(summary.attendanceSummary.recentDays.size <= 31)

                // Fees invariants (non-negative & bounded)
                val fees = summary.feesSummary
                assertTrue(fees.pendingAmountInr >= 0)
                assertTrue(fees.paidTotalInr >= 0)
                assertTrue(fees.totalDuePaise >= 0L)
                assertTrue(fees.totalPaidPaise >= 0L)
                assertTrue(fees.lateFinePaise >= 0L)
                assertTrue(fees.nextInstallmentAmountPaise >= 0L)
                assertTrue(fees.receipts.size <= ChildSummaryMapper.MAX_RECEIPTS)
                fees.receipts.forEach { receipt ->
                    assertTrue(receipt.amountInr >= 0)
                    assertTrue(receipt.amountPaise >= 0L)
                }
                fees.dueItems.forEach { item ->
                    assertTrue(item.amountInr >= 0)
                    assertTrue(item.amountPaise >= 0L)
                }
                fees.installments.forEach { inst ->
                    assertTrue(inst.amountPaise >= 0L)
                }

                // Results invariants (zero NaN/Infinity, strictly bounded)
                assertTrue(summary.results.size <= ChildSummaryMapper.MAX_RESULTS)
                summary.results.forEach { exam ->
                    assertFalse(exam.percentage.isNaN())
                    assertFalse(exam.percentage.isInfinite())
                    assertTrue(exam.percentage in 0.0..100.0)
                    assertFalse(exam.totalObtained.isNaN())
                    assertFalse(exam.totalObtained.isInfinite())
                    assertTrue(exam.totalObtained >= 0.0)
                    assertTrue(exam.totalMax >= 0)
                    exam.subjects.forEach { subj ->
                        assertFalse(subj.obtained.isNaN())
                        assertFalse(subj.obtained.isInfinite())
                        assertTrue(subj.obtained >= 0.0)
                        assertTrue(subj.maxMarks >= 0)
                    }
                }

                // Notices & diary bounded
                assertTrue(summary.latestNotices.size <= ChildSummaryMapper.MAX_NOTICES)
                assertTrue(summary.diaryEntries.size <= ChildSummaryMapper.MAX_DIARY)
            }
        }
    }

    private fun generateChaosPayload(rng: Random, idx: Int): Map<String, Any?> {
        val statusOptions = listOf("ACTIVE", "LEFT", "INVALID", "", null, 123, true, emptyList<Any>())
        val map = LinkedHashMap<String, Any?>()
        map["schemaVersion"] = randomAnyScalar(rng, includeValidSchema = true)
        map["status"] = statusOptions[rng.nextInt(statusOptions.size)]
        map["orgId"] = randomAnyScalar(rng)
        map["schoolId"] = randomAnyScalar(rng)
        map["schoolDisplayName"] = randomAnyScalar(rng)
        map["childKey"] = randomAnyScalar(rng)
        map["childName"] = randomAnyScalar(rng)
        map["className"] = randomAnyScalar(rng)
        map["section"] = randomAnyScalar(rng)
        map["rollNo"] = randomAnyScalar(rng)
        map["photoUrl"] = listOf(null, "http://insecure.com/a.jpg", "https://cdn.test/$idx.png", 99, "\u0000\uFFFD").random(rng)
        map["updatedAtMs"] = randomAnyScalar(rng)
        map["publishedAtMs"] = randomAnyScalar(rng)
        map["readOnlyUntilMs"] = randomAnyScalar(rng)
        map["leftDateMs"] = randomAnyScalar(rng)
        map["truncated"] = listOf(true, false, "true", null, 1).random(rng)

        map["attendance"] = if (rng.nextInt(5) == 0) {
            randomAnyScalar(rng)
        } else {
            mapOf<Any?, Any?>(
                123 to "non-string-key",
                "percentage" to randomAnyScalar(rng),
                "monthKey" to listOf("2026-12", "bad-month", "2026-99", null, 42).random(rng),
                "presentDays" to randomAnyScalar(rng),
                "absentDays" to randomAnyScalar(rng),
                "recentDays" to randomNoiseList(rng, 45) {
                    mapOf<Any?, Any?>(
                        "date" to randomAnyScalar(rng),
                        "status" to listOf("P", "A", "L", "H", "HD", "??", null, 999).random(rng),
                    )
                },
            )
        }

        map["fees"] = if (rng.nextInt(5) == 0) {
            randomAnyScalar(rng)
        } else {
            mapOf<Any?, Any?>(
                "totalDue" to randomAnyScalar(rng),
                "totalDuePaise" to randomAnyScalar(rng),
                "totalPaidPaise" to randomAnyScalar(rng),
                "lateFinePaise" to randomAnyScalar(rng),
                "nextInstallmentAmountPaise" to randomAnyScalar(rng),
                "pendingMonths" to randomNoiseList(rng, 8) { randomAnyScalar(rng) },
                "lastReceipts" to randomNoiseList(rng, 20) {
                    mapOf<Any?, Any?>(
                        "receiptId" to randomAnyScalar(rng),
                        "amount" to randomAnyScalar(rng),
                        "date" to randomAnyScalar(rng),
                        "paid" to randomAnyScalar(rng),
                    )
                },
                "installments" to randomNoiseList(rng, 10) {
                    mapOf<Any?, Any?>(
                        "dueDate" to randomAnyScalar(rng),
                        "amountPaise" to randomAnyScalar(rng),
                        "paid" to randomAnyScalar(rng),
                    )
                },
            )
        }

        map["results"] = randomNoiseList(rng, 12) {
            mapOf<Any?, Any?>(
                "resultId" to randomAnyScalar(rng),
                "examName" to randomAnyScalar(rng),
                "percentage" to randomAnyScalar(rng),
                "totalObtained" to randomAnyScalar(rng),
                "totalMax" to randomAnyScalar(rng),
                "subjects" to randomNoiseList(rng, 15) {
                    mapOf<Any?, Any?>(
                        "name" to randomAnyScalar(rng),
                        "obtained" to randomAnyScalar(rng),
                        "max" to randomAnyScalar(rng),
                    )
                },
            )
        }

        map["notices"] = randomNoiseList(rng, 18) {
            mapOf<Any?, Any?>(
                "id" to randomAnyScalar(rng),
                "title" to randomAnyScalar(rng),
                "body" to randomAnyScalar(rng),
                "date" to randomAnyScalar(rng),
                "pinned" to randomAnyScalar(rng),
                "publishedAtMs" to randomAnyScalar(rng),
            )
        }

        map["diary"] = randomNoiseList(rng, 18) {
            mapOf<Any?, Any?>(
                "id" to randomAnyScalar(rng),
                "subject" to randomAnyScalar(rng),
                "text" to randomAnyScalar(rng),
                "kind" to listOf("HOMEWORK", "NOTE", "WEIRD", null, 5).random(rng),
                "dueDate" to randomAnyScalar(rng),
                "date" to randomAnyScalar(rng),
            )
        }
        return map
    }

    private fun randomNoiseList(rng: Random, maxItems: Int, elementFactory: () -> Any?): Any? {
        return when (rng.nextInt(10)) {
            0 -> null
            1 -> "not-a-list"
            2 -> 404
            else -> List(rng.nextInt(maxItems + 1)) {
                if (rng.nextInt(6) == 0) randomAnyScalar(rng) else elementFactory()
            }
        }
    }

    private fun randomAnyScalar(rng: Random, includeValidSchema: Boolean = false): Any? {
        val pool = listOf<Any?>(
            null,
            "",
            " ",
            "0",
            "-999999999999",
            "99999999999999999999999999999999999999999999999999", // >48 chars huge decimal
            "1500.555",
            "1e308",
            "NaN",
            "Infinity",
            "2026-02-31",
            "2026-12-14T22:00:00Z",
            "hello\u0000world\u200B\uFFFD",
            if (includeValidSchema) 1 else 0,
            -1,
            Long.MIN_VALUE,
            Long.MAX_VALUE,
            Double.NaN,
            Double.POSITIVE_INFINITY,
            Double.NEGATIVE_INFINITY,
            -42.75,
            true,
            mapOf(1 to 2),
            listOf("x", 1),
        )
        return pool[rng.nextInt(pool.size)]
    }
}
