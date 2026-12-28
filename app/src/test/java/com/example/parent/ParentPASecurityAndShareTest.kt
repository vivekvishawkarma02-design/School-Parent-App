package com.example.parent

import com.example.parent.data.ParentSyncedSuitePolicy
import com.example.parent.util.ParentShareExport
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ParentPASecurityAndShareTest {

    private fun resolveRepoRoot(): File {
        var current: File? = File(".").absoluteFile
        while (current != null) {
            if (File(current, "settings.gradle.kts").exists() && File(current, "app").isDirectory) {
                return current
            }
            current = current.parentFile
        }
        return File(".").absoluteFile
    }

    @Test
    fun `ParentSuiteCloudSync contains zero guardianLinks client REST self-link writes`() {
        val syncFile = File(
            resolveRepoRoot(),
            "app/src/main/java/com/example/parent/data/ParentSuiteCloudSync.kt"
        )
        assertTrue(syncFile.exists())
        val code = syncFile.readText(Charsets.UTF_8)
        assertFalse("proofChildKey client self-link must be removed", code.contains("proofChildKey"))
        assertFalse("guardianLinks client REST write path must be removed", code.contains("/guardianLinks/"))
        assertTrue("Must invoke registerParentSuiteAccess Cloud Function", code.contains("registerParentSuiteAccess"))
    }

    @Test
    fun `games chess wiki AI and regional languages default to FALSE`() {
        val defaults = ParentSyncedSuitePolicy()
        assertFalse(defaults.allowParentOfflineChess)
        assertFalse(defaults.allowParentChildWiki)
        assertFalse(defaults.allowParentAiHelper)
        assertFalse(defaults.regionalLanguagesEnabled)
    }

    @Test
    fun `ParentShareExport formats minimal EN and HI headers and payment notice disclaimers`() {
        val hiHeader = ParentShareExport.formatHeader("Demo School", "Aarav", "Progress Report", isHindi = true)
        assertTrue(hiHeader.contains("Demo School"))
        assertTrue(hiHeader.contains("छात्र: Aarav"))
        val enHeader = ParentShareExport.formatHeader("Demo School", "Aarav", "Progress Report", isHindi = false)
        assertTrue(enHeader.contains("Student: Aarav"))

        val noticeHi = ParentShareExport.formatFeeNoticeBody("Aarav", "TXN-500-1234", 500, "998877", isHindi = true)
        assertTrue(noticeHi.contains("[Ref:TXN-500-1234]"))
        assertTrue(noticeHi.contains("पुष्टि स्कूल करेगा"))
        assertFalse(noticeHi.startsWith("["))
        assertFalse(noticeHi.contains("सत्यापित"))

        val noticeEn = ParentShareExport.formatFeeNoticeBody("Aarav", "TXN-500-1234", 500, "998877", isHindi = false)
        assertTrue(noticeEn.contains("payment confirmation is done by the school"))
        assertFalse(noticeEn.startsWith("["))
        assertFalse(noticeEn.contains("Paid"))
        assertEquals(noticeEn.contains("₹500"), true)
    }
}
