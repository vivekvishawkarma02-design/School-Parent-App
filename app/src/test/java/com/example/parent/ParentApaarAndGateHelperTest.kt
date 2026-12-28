package com.example.parent

import com.example.parent.util.ParentApaarAndGateHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ParentApaarAndGateHelperTest {

    @Test
    fun `APAAR masking protects full 12-digit ID and formats gate OTP safely`() {
        assertEquals("XXXX-XXXX-9012", ParentApaarAndGateHelper.maskApaarId("1234 5678 9012"))
        assertEquals("Not linked", ParentApaarAndGateHelper.maskApaarId("12345"))
        val hint = ParentApaarAndGateHelper.formatGatePassOtpHint("482910", isHindi = false)
        assertTrue(hint.contains("482910"))
        assertFalse(ParentApaarAndGateHelper.formatGatePassOtpHint("12", isHindi = false).contains("OTP:"))
    }
}
