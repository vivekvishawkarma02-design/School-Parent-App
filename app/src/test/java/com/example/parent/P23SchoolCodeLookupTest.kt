package com.example.parent

import com.example.parent.data.FirebaseSchoolLookupClient
import com.example.parent.data.OrgCodeDocReadResult
import com.example.parent.data.ParentReadMeter
import com.example.parent.data.SchoolCodeNormalizer
import com.example.parent.data.SchoolLookupDiagnosticSnapshot
import com.example.parent.data.SchoolLookupResult
import com.example.parent.data.SchoolOrgRecord
import com.example.parent.data.orgCodeDocId
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for P23: aligning `orgCodes` lookup doc IDs and 4..30 length bounds with Main rules.
 */
class P23SchoolCodeLookupTest {

    // NOTE: This regex MUST match Main's `firestore.rules` helper `n2(I)` for `match /orgCodes/{I}`:
    // 4 to 30 chars, lowercase letters/digits/hyphens, starting and ending with [a-z0-9].
    private val mainRuleOrgCodeN2Regex = Regex("""^[a-z0-9][a-z0-9-]{2,28}[a-z0-9]$""")

    @Test
    fun `orgCodeDocId normalizes spaces hyphens Devanagari digits lengths and 28-char example`() {
        assertEquals(4, SchoolCodeNormalizer.MIN_LENGTH)
        assertEquals(30, SchoolCodeNormalizer.MAX_LENGTH)

        // Spaces and hyphens are stripped; output doc id is lowercase.
        assertEquals("cpi123", orgCodeDocId("cpi 123"))
        assertEquals("cpi123", orgCodeDocId("CPI-123"))
        assertEquals("demo01", orgCodeDocId(SchoolCodeNormalizer.DEMO_SCHOOL_CODE))

        // Devanagari digits fold to ASCII digits; zero-width/full-width chars fold cleanly.
        assertEquals("abc1234", orgCodeDocId("ａｂｃ－१२३४\u200B"))
        assertEquals("ab01", orgCodeDocId("AB ०१"))

        // 4-char lower bound & 30-char upper bound are valid; 31-char fails with TooLong.
        val len4 = "ABCD"
        val len30 = "A1B2C3D4E5F6G7H8I9J0KLMNOPQRST"
        val len31 = "${len30}U"
        assertEquals(4, len4.length)
        assertEquals(30, len30.length)
        assertEquals(31, len31.length)

        assertTrue(SchoolCodeNormalizer.validate(len4) is SchoolCodeNormalizer.ValidationResult.Valid)
        assertEquals("abcd", orgCodeDocId(len4))
        assertTrue(SchoolCodeNormalizer.validate(len30) is SchoolCodeNormalizer.ValidationResult.Valid)
        assertEquals(len30.lowercase(), orgCodeDocId(len30))
        assertEquals(SchoolCodeNormalizer.ValidationResult.TooLong, SchoolCodeNormalizer.validate(len31))
        assertEquals(SchoolCodeNormalizer.ValidationResult.TooShort, SchoolCodeNormalizer.validate("AB1"))

        // 28-char example (used solely as a test fixture, never in docs/UI/logs).
        val example28 = "VIVEKVISHWAKARMA0050GMAILCOM"
        assertEquals(28, example28.length)
        assertTrue(SchoolCodeNormalizer.validate(example28) is SchoolCodeNormalizer.ValidationResult.Valid)
        assertEquals("vivekvishwakarma0050gmailcom", orgCodeDocId(example28))
    }

    @Test
    fun `every valid 4 to 30 normalized code yields a doc id matching Main n2 regex`() {
        val samples = mutableListOf(
            "SCH01",
            "DEMO01",
            "cpi 123",
            "CPI-123",
            "ａｂｃ－१२३४\u200B",
            "VIVEKVISHWAKARMA0050GMAILCOM",
        )
        for (len in SchoolCodeNormalizer.MIN_LENGTH..SchoolCodeNormalizer.MAX_LENGTH) {
            samples += buildString(len) {
                for (i in 0 until len) {
                    append(if (i % 3 == 0) ('0' + (i % 10)) else ('A' + (i % 26)))
                }
            }
        }

        samples.forEach { raw ->
            val validation = SchoolCodeNormalizer.validate(raw)
            assertTrue("Expected valid for '$raw' but got $validation", validation is SchoolCodeNormalizer.ValidationResult.Valid)
            val normalized = (validation as SchoolCodeNormalizer.ValidationResult.Valid).normalizedCode
            val docId = orgCodeDocId(normalized)
            assertTrue(
                "Doc id '$docId' (from '$raw', len=${docId.length}) must match Main n2 regex",
                mainRuleOrgCodeN2Regex.matches(docId),
            )
            assertEquals(docId, docId.lowercase())
        }

        // Documented limitation: hyphen is stripped by SchoolCodeNormalizer.normalize(), so a
        // hyphenated doc id on Main (e.g. "cpi-123") can never be matched by Parent lookup.
        assertFalse(orgCodeDocId("CPI-123").contains('-'))
    }

    @Test
    fun `lookup client queries lowercase doc id and case-sensitive fake rejects uppercase id`() = runTest {
        val queriedIds = mutableListOf<String>()
        val caseSensitiveDocs = mapOf(
            "sch01" to mapOf<String, Any?>("orgId" to "org_sch", "name" to "Sunrise School"),
            "vivekvishwakarma0050gmailcom" to mapOf<String, Any?>("orgId" to "org_28", "name" to "Sample Academy"),
        )
        val meter = ParentReadMeter(isDebugBuild = false)
        val client = FirebaseSchoolLookupClient(
            readMeter = meter,
            docFetcher = { docId ->
                queriedIds += docId
                val data = caseSensitiveDocs[docId]
                OrgCodeDocReadResult.Success(exists = data != null, data = data)
            },
        )

        // Prove our fake rejects uppercase doc ids just like real Firestore.
        assertFalse(caseSensitiveDocs.containsKey("SCH01"))
        assertFalse(caseSensitiveDocs.containsKey("VIVEKVISHWAKARMA0050GMAILCOM"))

        val shortRes = client.lookupSchoolByCode("  sch - 01 ")
        assertEquals(
            SchoolLookupResult.Found(
                SchoolOrgRecord(code = "SCH01", orgId = "org_sch", name = "Sunrise School"),
            ),
            shortRes,
        )

        val longRes = client.lookupSchoolByCode("VIVEKVISHWAKARMA0050GMAILCOM")
        assertEquals(
            SchoolLookupResult.Found(
                SchoolOrgRecord(code = "VIVEKVISHWAKARMA0050GMAILCOM", orgId = "org_28", name = "Sample Academy"),
            ),
            longRes,
        )

        // Too-long (31 chars) is rejected client-side before any Firestore read.
        val tooLongRes = client.lookupSchoolByCode("1234567890ABCDEF1234567890ABCDE")
        assertEquals(SchoolLookupResult.NotFound, tooLongRes)

        assertEquals(listOf("sch01", "vivekvishwakarma0050gmailcom"), queriedIds)
        assertEquals(2, meter.lookupReads)
        assertEquals(2, meter.serverDocsRead)
    }

    @Test
    fun `link check shareable summary surfaces rule mismatch hint on PERMISSION_DENIED`() {
        val denied = SchoolLookupDiagnosticSnapshot(
            schoolCodeEntered = "SCH01",
            lookupResultLabel = "PERMISSION_DENIED",
            lastErrorCode = "E-LINK-02",
        )
        assertTrue(denied.toShareableSummary().contains("hint=code_format_rule_mismatch"))

        val ok = SchoolLookupDiagnosticSnapshot(
            schoolCodeEntered = "SCH01",
            orgIdTail = "...01ab",
            lookupResultLabel = "FOUND",
        )
        assertFalse(ok.toShareableSummary().contains("hint="))
    }
}
