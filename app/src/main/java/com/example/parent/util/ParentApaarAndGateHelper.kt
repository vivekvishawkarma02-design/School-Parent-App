package com.example.parent.util

import com.example.parent.model.i18n.parentUiStr
import com.example.parent.model.i18n.parentUiFmt

/**
 * Privacy-safe Parent helper for APAAR ID masking & Gate Pass OTP display.
 * Zero extra permissions; never exposes full 12-digit APAAR ID in share text.
 */
object ParentApaarAndGateHelper {

    fun maskApaarId(raw: String): String {
        val digits = raw.filter(Char::isDigit)
        return if (digits.length == 12) {
            "XXXX-XXXX-${digits.takeLast(4)}"
        } else {
            "Not linked"
        }
    }

    fun formatDigitalConsentNotice(studentName: String, isHindi: Boolean): String = parentUiFmt(isHindi, "{0} के लिए APAAR ID / UDISE+ हेतु केवल अभिभावक की सहमति के बाद ही डेटा साझा किया जाएगा।", "APAAR ID / UDISE+ record for {0} is shared only after explicit parent digital consent.", studentName)

    fun formatGatePassOtpHint(otp: String, isHindi: Boolean): String {
        val clean = otp.filter(Char::isDigit).take(6)
        if (clean.length != 6) return parentUiStr(isHindi, "कोई सक्रिय गेट पास OTP नहीं", "No active Gate Pass OTP")
        return parentUiFmt(isHindi, "गेट निकास OTP: {0} — केवल अधिकृत अभिभावक ही स्कूल गार्ड को दिखाएँ।", "Gate Exit OTP: {0} — show only to the authorized school guard during pickup.", clean)
    }
}
