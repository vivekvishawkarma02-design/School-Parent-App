package com.example.parent.util

import com.example.parent.model.i18n.parentUiStr
import com.example.parent.model.i18n.parentUiFmt

/**
 * Unified minimal-data share/export formatter for Parent App reports, receipts, and notices.
 * Includes only display fields already visible on screen; never attaches phone/address/tokens.
 */
object ParentShareExport {

    fun formatHeader(
        schoolName: String,
        childName: String,
        title: String,
        isHindi: Boolean,
    ): String {
        val safeSchool = schoolName.trim().ifBlank { parentUiStr(isHindi, "स्कूल", "School") }
        val safeChild = childName.trim().ifBlank { parentUiStr(isHindi, "छात्र", "Student") }
        val safeTitle = title.trim()
        return buildString {
            appendLine(safeSchool)
            append(parentUiFmt(isHindi, "छात्र: {0}", "Student: {0}", safeChild))
            if (safeTitle.isNotEmpty()) {
                appendLine()
                append(safeTitle)
            }
        }
    }

    fun formatFeeNoticeBody(
        childName: String,
        refCode: String,
        amountRupees: Int,
        utr: String,
        isHindi: Boolean,
    ): String {
        val safeChild = childName.trim().ifBlank { parentUiStr(isHindi, "छात्र", "Student") }
        val safeUtr = utr.trim().take(40)
        val disclaimer = parentUiStr(isHindi, "यह केवल स्कूल को सूचना है; भुगतान की पुष्टि स्कूल करेगा।", "This is only a notice to the school; payment confirmation is done by the school.")
        return "UPI payment notice for $safeChild [Ref:${refCode.trim()}] ₹$amountRupees UTR:$safeUtr — $disclaimer"
    }
}
