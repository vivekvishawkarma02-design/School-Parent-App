package com.example.parent.util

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

    fun formatDigitalConsentNotice(studentName: String, isHindi: Boolean): String = if (isHindi) {
        "$studentName के लिए APAAR ID / UDISE+ हेतु केवल अभिभावक की सहमति के बाद ही डेटा साझा किया जाएगा।"
    } else {
        "APAAR ID / UDISE+ record for $studentName is shared only after explicit parent digital consent."
    }

    fun formatGatePassOtpHint(otp: String, isHindi: Boolean): String {
        val clean = otp.filter(Char::isDigit).take(6)
        if (clean.length != 6) return if (isHindi) "कोई सक्रिय गेट पास OTP नहीं" else "No active Gate Pass OTP"
        return if (isHindi) {
            "गेट निकास OTP: $clean — केवल अधिकृत अभिभावक ही स्कूल गार्ड को दिखाएँ।"
        } else {
            "Gate Exit OTP: $clean — show only to the authorized school guard during pickup."
        }
    }
}
