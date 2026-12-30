package com.example.parent.util

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.parent.R
import com.example.parent.model.AttendanceSummary
import com.example.parent.model.ExamResult
import com.example.parent.model.FeeReceipt
import com.example.parent.model.FeesSummary
import com.example.parent.ui.theme.ParentDisplayFormatters
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.ceil
import kotlin.math.floor
import com.example.parent.model.i18n.parentUiStr

data class AttendanceEligibility(
    val attendedDays: Int,
    val trackedDays: Int,
    val currentPct: Int,
    val targetPct: Int,
    val statusKind: Int, // 1 = on track, -1 = recovery needed, 0 = insufficient tracked days
    val neededConsecutivePresent: Int,
    val safeAbsencesRemaining: Int,
)

/**
 * Pure-Kotlin PDF 1.4 generator and attendance eligibility calculator.
 * Kept free of Compose/UI-screen color checks and works deterministically in both
 * Android runtime and JVM/Robolectric tests without native PdfDocument shadows.
 */
object ParentReportPdfGenerator {

    fun calculateAttendanceEligibility(
        summary: AttendanceSummary,
        targetPct: Int = 75,
    ): AttendanceEligibility {
        val tracked = summary.presentCount + summary.absentCount + summary.leaveCount
        if (tracked <= 0) {
            return AttendanceEligibility(
                attendedDays = 0,
                trackedDays = 0,
                currentPct = summary.percentage.coerceIn(0, 100),
                targetPct = targetPct,
                statusKind = 0,
                neededConsecutivePresent = 0,
                safeAbsencesRemaining = 0,
            )
        }
        val present = summary.presentCount.coerceAtLeast(0)
        val safeTarget = targetPct.coerceIn(1, 99)
        val lhs = present * 100
        val rhs = safeTarget * tracked
        return if (lhs >= rhs) {
            val buffer = floor((lhs - rhs).toDouble() / safeTarget.toDouble()).toInt().coerceAtLeast(0)
            AttendanceEligibility(
                attendedDays = present,
                trackedDays = tracked,
                currentPct = summary.percentage.coerceIn(0, 100),
                targetPct = safeTarget,
                statusKind = 1,
                neededConsecutivePresent = 0,
                safeAbsencesRemaining = buffer,
            )
        } else {
            val deficit = (rhs - lhs).toDouble()
            val gainPerDay = (100 - safeTarget).toDouble()
            val needed = ceil(deficit / gainPerDay).toInt().coerceAtLeast(1)
            AttendanceEligibility(
                attendedDays = present,
                trackedDays = tracked,
                currentPct = summary.percentage.coerceIn(0, 100),
                targetPct = safeTarget,
                statusKind = -1,
                neededConsecutivePresent = needed,
                safeAbsencesRemaining = 0,
            )
        }
    }

    fun buildExamResultPdfBytes(
        childName: String,
        schoolName: String,
        classLabel: String,
        result: ExamResult,
        remarks: String = "",
        rollNumber: String = "",
        admissionNo: String = "",
        attendancePct: Int? = null,
        reportHeading: String = "PROGRESS REPORT CARD",
    ): ByteArray {
        val cleanRoll = safeAscii(rollNumber, "")
        val cleanAdm = safeAscii(admissionNo, "")
        val idMeta = listOfNotNull(
            classLabel.takeIf { it.isNotBlank() },
            cleanRoll.takeIf { it.isNotBlank() }?.let { "Roll: $it" },
            cleanAdm.takeIf { it.isNotBlank() }?.let { "Adm: $it" },
        ).joinToString(" | ").ifBlank { "Academic Record" }
        val builder = SimplePdfDocBuilder(
            title = safeAscii(reportHeading, "PROGRESS REPORT CARD"),
            subtitle = "${safeAscii(schoolName, "School Portal")} | Student: ${safeAscii(childName, "Student")} ($idMeta)",
        )
        builder.addSectionHeader(safeAscii(result.examNameEn.ifBlank { result.examNameHi }, "Assessment"))
        builder.addKeyValue("Term / Cycle", result.termLabel.ifBlank { "-" })
        if (attendancePct != null) {
            builder.addKeyValue("Attendance Rate", "${attendancePct.coerceIn(0, 100)}%")
        }
        val statusText = when (result.passed) {
            true -> "PASSED"
            false -> "NEEDS IMPROVEMENT"
            null -> "EVALUATED"
        }
        builder.addKeyValue("Overall Score", "${ParentDisplayFormatters.formatScoreNumber(result.percentage)}%  |  Grade: ${result.grade.ifBlank { "-" }}  |  Status: $statusText")
        if (result.totalMax > 0) {
            builder.addKeyValue("Aggregate Marks", "${ParentDisplayFormatters.formatScoreNumber(result.totalObtained)} / ${result.totalMax}")
        }
        builder.addSpacer(8f)
        builder.addSectionHeader("Subject Breakdown (${result.subjects.size})")
        builder.addTableRow("SUBJECT", "MARKS", "GRADE", bold = true)
        result.subjects.forEach { subject ->
            val subName = safeAscii(subject.subjectEn.ifBlank { subject.subjectHi }, "Subject")
            val markStr = "${ParentDisplayFormatters.formatScoreNumber(subject.obtained)} / ${subject.maxMarks}"
            val gradeStr = subject.grade.ifBlank { "-" }
            builder.addTableRow(subName, markStr, gradeStr, bold = false)
        }
        val cleanRemarks = safeAscii(remarks.ifBlank { result.remarksEn.ifBlank { result.remarksHi } }, "")
        if (cleanRemarks.isNotBlank()) {
            builder.addSpacer(8f)
            builder.addSectionHeader("Teacher Remarks")
            builder.addWrappedParagraph(cleanRemarks)
        }
        return builder.build()
    }

    fun buildAllResultsPdfBytes(
        childName: String,
        schoolName: String,
        classLabel: String,
        results: List<ExamResult>,
        rollNumber: String = "",
        admissionNo: String = "",
        attendancePct: Int? = null,
        reportHeading: String = "ACADEMIC PERFORMANCE PORTFOLIO",
    ): ByteArray {
        val cleanRoll = safeAscii(rollNumber, "")
        val cleanAdm = safeAscii(admissionNo, "")
        val idMeta = listOfNotNull(
            classLabel.takeIf { it.isNotBlank() },
            cleanRoll.takeIf { it.isNotBlank() }?.let { "Roll: $it" },
            cleanAdm.takeIf { it.isNotBlank() }?.let { "Adm: $it" },
        ).joinToString(" | ").ifBlank { "Academic Record" }
        val builder = SimplePdfDocBuilder(
            title = safeAscii(reportHeading, "ACADEMIC PERFORMANCE PORTFOLIO"),
            subtitle = "${safeAscii(schoolName, "School Portal")} | Student: ${safeAscii(childName, "Student")} ($idMeta)",
        )
        builder.addSectionHeader("Cumulative Exam Summary (${results.size} Exams)")
        if (attendancePct != null) {
            builder.addKeyValue("Attendance Rate", "${attendancePct.coerceIn(0, 100)}%")
        }
        results.forEachIndexed { index, exam ->
            val examTitle = safeAscii(exam.examNameEn.ifBlank { exam.examNameHi }, "Exam ${index + 1}")
            val pctStr = "${ParentDisplayFormatters.formatScoreNumber(exam.percentage)}%"
            val totalStr = if (exam.totalMax > 0) " (${ParentDisplayFormatters.formatScoreNumber(exam.totalObtained)}/${exam.totalMax})" else ""
            builder.addKeyValue(examTitle, "$pctStr | Grade ${exam.grade.ifBlank { "-" }}$totalStr")
            exam.subjects.take(8).forEach { sub ->
                builder.addBodyLine("  - ${safeAscii(sub.subjectEn.ifBlank { sub.subjectHi }, "Subject")}: ${ParentDisplayFormatters.formatScoreNumber(sub.obtained)}/${sub.maxMarks} (${sub.grade.ifBlank { "-" }})")
            }
            if (index < results.lastIndex) builder.addSpacer(6f)
        }
        return builder.build()
    }

    /**
     * Renders Devanagari + English report card cleanly using Android's PdfDocument & bundled Hindi font,
     * falling back to pure-Kotlin %PDF-1.4 bytes in headless JVM environments.
     */
    fun buildBilingualVisualExamPdfBytes(
        context: Context,
        childName: String,
        schoolName: String,
        classLabel: String,
        rollNumber: String,
        admissionNo: String,
        attendancePct: Int?,
        institutionLabel: String,
        result: ExamResult,
        isHindi: Boolean,
    ): ByteArray = runCatching {
        val doc = PdfDocument()
        val devanagariFont = runCatching {
            ResourcesCompat.getFont(context, R.font.noto_sans_devanagari)
        }.getOrNull() ?: Typeface.SANS_SERIF
        val bodyFont = Typeface.create(devanagariFont, Typeface.NORMAL)
        val boldFont = Typeface.create(devanagariFont, Typeface.BOLD)

        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val headerBg = Paint().apply { color = android.graphics.Color.rgb(18, 61, 125) }
        val sectionBg = Paint().apply { color = android.graphics.Color.rgb(235, 242, 252) }
        val linePaint = Paint().apply {
            color = android.graphics.Color.rgb(195, 206, 224)
            strokeWidth = 1f
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldFont
            textSize = 16f
            color = android.graphics.Color.WHITE
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bodyFont
            textSize = 10f
            color = android.graphics.Color.WHITE
        }
        val headPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldFont
            textSize = 11.5f
            color = android.graphics.Color.rgb(18, 61, 125)
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bodyFont
            textSize = 10.5f
            color = android.graphics.Color.rgb(25, 32, 46)
        }
        val boldTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldFont
            textSize = 10.5f
            color = android.graphics.Color.rgb(25, 32, 46)
        }

        canvas.drawRect(0f, 0f, 595f, 88f, headerBg)
        canvas.drawText(schoolName.ifBlank { "School Parent Suite" }.take(54), 36f, 36f, titlePaint)
        val subtitle = "$institutionLabel · ${if (isHindi) result.examNameHi.ifBlank { result.examNameEn } else result.examNameEn.ifBlank { result.examNameHi }}"
        canvas.drawText(subtitle.take(72), 36f, 60f, subPaint)

        var y = 116f
        canvas.drawRect(36f, y - 16f, 559f, y + 8f, sectionBg)
        canvas.drawText(parentUiStr(isHindi, "छात्र विवरण व उपस्थिति", "Student Profile & Attendance"), 44f, y, headPaint)
        y += 26f
        canvas.drawText("${if (isHindi) "नाम" else "Student"}: $childName", 44f, y, boldTextPaint)
        val meta = listOfNotNull(
            classLabel.takeIf { it.isNotBlank() },
            rollNumber.takeIf { it.isNotBlank() }?.let { "${if (isHindi) "रोल नं." else "Roll"}: $it" },
            admissionNo.takeIf { it.isNotBlank() }?.let { "${if (isHindi) "प्रवेश नं." else "Adm"}: $it" },
            attendancePct?.let { "${if (isHindi) "उपस्थिति" else "Attendance"}: $it%" },
        ).joinToString("  |  ")
        y += 18f
        if (meta.isNotBlank()) {
            canvas.drawText(meta.take(86), 44f, y, textPaint)
            y += 22f
        }

        val scoreLine = "${if (isHindi) "कुल प्रतिशत" else "Overall Score"}: ${ParentDisplayFormatters.formatScoreNumber(result.percentage)}%   |   ${if (isHindi) "ग्रेड" else "Grade"}: ${result.grade.ifBlank { "-" }}"
        canvas.drawText(scoreLine, 44f, y, boldTextPaint)
        y += 26f

        canvas.drawRect(36f, y - 16f, 559f, y + 8f, sectionBg)
        canvas.drawText(parentUiStr(isHindi, "विषय-वार अंक तालिका", "Subject-Wise Marks Breakdown"), 44f, y, headPaint)
        y += 24f
        canvas.drawText(parentUiStr(isHindi, "विषय", "SUBJECT"), 44f, y, boldTextPaint)
        canvas.drawText(parentUiStr(isHindi, "अंक", "MARKS"), 340f, y, boldTextPaint)
        canvas.drawText(parentUiStr(isHindi, "ग्रेड", "GRADE"), 475f, y, boldTextPaint)
        y += 8f
        canvas.drawLine(36f, y, 559f, y, linePaint)
        y += 18f

        result.subjects.take(18).forEach { sub ->
            if (y > 760f) return@forEach
            val label = (if (isHindi) sub.subjectHi.ifBlank { sub.subjectEn } else sub.subjectEn.ifBlank { sub.subjectHi }).ifBlank { "Subject" }
            canvas.drawText(label.take(36), 44f, y, textPaint)
            canvas.drawText("${ParentDisplayFormatters.formatScoreNumber(sub.obtained)} / ${sub.maxMarks}", 340f, y, textPaint)
            canvas.drawText(sub.grade.ifBlank { "-" }, 475f, y, boldTextPaint)
            y += 20f
        }

        val remarks = (if (isHindi) result.remarksHi.ifBlank { result.remarksEn } else result.remarksEn.ifBlank { result.remarksHi }).trim()
        if (remarks.isNotBlank() && y < 740f) {
            y += 10f
            canvas.drawRect(36f, y - 16f, 559f, y + 8f, sectionBg)
            canvas.drawText(parentUiStr(isHindi, "शिक्षक की टिप्पणी", "Teacher Remarks"), 44f, y, headPaint)
            y += 24f
            canvas.drawText(remarks.take(86), 44f, y, textPaint)
        }

        doc.finishPage(page)
        val out = ByteArrayOutputStream()
        doc.writeTo(out)
        doc.close()
        val bytes = out.toByteArray()
        require(bytes.size > 128)
        bytes
    }.getOrElse {
        buildExamResultPdfBytes(
            childName = childName,
            schoolName = schoolName,
            classLabel = classLabel,
            result = result,
            remarks = if (isHindi) result.remarksHi.ifBlank { result.remarksEn } else result.remarksEn.ifBlank { result.remarksHi },
            rollNumber = rollNumber,
            admissionNo = admissionNo,
            attendancePct = attendancePct,
        )
    }

    fun buildFeeStatementPdfBytes(
        childName: String,
        schoolName: String,
        summary: FeesSummary,
        currencyFormatter: (Long) -> String,
    ): ByteArray {
        val builder = SimplePdfDocBuilder(
            title = "SCHOOL FEE STATEMENT",
            subtitle = "${safeAscii(schoolName, "School Portal")} | Student: ${safeAscii(childName, "Student")}",
        )
        builder.addSectionHeader("Account Overview")
        builder.addKeyValue("Pending Balance", safeAscii(currencyFormatter(summary.effectiveDuePaise), "Rs. 0"))
        if (summary.hasPaidTotal) {
            builder.addKeyValue("Total Paid to Date", safeAscii(currencyFormatter(summary.effectivePaidPaise), "Rs. 0"))
        }
        if (summary.dueDateLabel.isNotBlank() && summary.dueDateLabel != "—") {
            builder.addKeyValue("Next Due Date", safeAscii(summary.dueDateLabel, "-"))
        }
        if (summary.lateFinePaise > 0L) {
            builder.addKeyValue("Late Fine", safeAscii(currencyFormatter(summary.lateFinePaise), "-"))
        }
        if (summary.lastReceiptNo.isNotBlank()) {
            builder.addKeyValue("Latest Receipt Ref", safeAscii(summary.lastReceiptNo, "-"))
        }
        if (summary.dueItems.isNotEmpty()) {
            builder.addSpacer(8f)
            builder.addSectionHeader("Pending Fee Heads (${summary.dueItems.size})")
            builder.addTableRow("FEE HEAD", "AMOUNT", "DUE DATE", bold = true)
            summary.dueItems.forEach { item ->
                builder.addTableRow(
                    safeAscii(item.label, "Fee"),
                    safeAscii(currencyFormatter(item.amountPaise), "-"),
                    safeAscii(item.dueDateLabel, "-"),
                    bold = false,
                )
            }
        }
        if (summary.receipts.isNotEmpty()) {
            builder.addSpacer(8f)
            builder.addSectionHeader("Recent Receipts (${summary.receipts.size})")
            builder.addTableRow("RECEIPT #", "AMOUNT", "DATE", bold = true)
            summary.receipts.take(15).forEach { rec ->
                builder.addTableRow(
                    safeAscii(rec.receiptId, "-"),
                    safeAscii(currencyFormatter(rec.amountPaise), "-"),
                    safeAscii(rec.dateLabel, "-"),
                    bold = false,
                )
            }
        }
        if (summary.policyNote.isNotBlank()) {
            builder.addSpacer(8f)
            builder.addSectionHeader("School Policy Note")
            builder.addWrappedParagraph(safeAscii(summary.policyNote, ""))
        }
        return builder.build()
    }

    fun buildFeeReceiptPdfBytes(
        childName: String,
        schoolName: String,
        receipt: FeeReceipt,
        currencyFormatter: (Long) -> String,
    ): ByteArray {
        val builder = SimplePdfDocBuilder(
            title = "OFFICIAL FEE RECEIPT",
            subtitle = "${safeAscii(schoolName, "School Portal")} | Student: ${safeAscii(childName, "Student")}",
        )
        builder.addSectionHeader("Receipt #${safeAscii(receipt.receiptId, "-")}")
        builder.addKeyValue("Particulars", safeAscii(receipt.titleEn.ifBlank { receipt.titleHi }, "School Fee"))
        builder.addKeyValue("Amount", safeAscii(currencyFormatter(receipt.amountPaise), "-"))
        builder.addKeyValue("Date", safeAscii(receipt.dateLabel, "-"))
        builder.addKeyValue("Payment Mode", safeAscii(receipt.paymentModeEn.ifBlank { receipt.paymentModeHi }, "-"))
        if (receipt.forMonths.isNotBlank()) {
            builder.addKeyValue("Period / Months", safeAscii(receipt.forMonths, "-"))
        }
        builder.addKeyValue("Verification Status", if (receipt.isPaid) "PAID & VERIFIED" else "PENDING VERIFICATION")
        builder.addSpacer(10f)
        builder.addWrappedParagraph("System-generated digital fee receipt from the School Parent Suite. Keep Receipt ID #${safeAscii(receipt.receiptId, "-")} for campus office records.")
        return builder.build()
    }

    fun buildAttendanceReportPdfBytes(
        childName: String,
        schoolName: String,
        summary: AttendanceSummary,
        targetPct: Int = 75,
    ): ByteArray {
        val eligibility = calculateAttendanceEligibility(summary, targetPct)
        val builder = SimplePdfDocBuilder(
            title = "ATTENDANCE SUMMARY & ELIGIBILITY",
            subtitle = "${safeAscii(schoolName, "School Portal")} | Student: ${safeAscii(childName, "Student")}",
        )
        builder.addSectionHeader("Period Overview: ${safeAscii(summary.monthLabelEn.ifBlank { summary.monthKey }, "Recent 30 Days")}")
        builder.addKeyValue("Attendance Rate", "${summary.percentage}%")
        builder.addKeyValue("Present Days", "${summary.presentCount}")
        builder.addKeyValue("Absent Days", "${summary.absentCount}")
        builder.addKeyValue("Approved Leave", "${summary.leaveCount}")
        builder.addKeyValue("Holidays", "${summary.holidayCount}")
        if (summary.lastMarkedDate.isNotBlank()) {
            builder.addKeyValue("Last Marked", safeAscii(summary.lastMarkedDate, "-"))
        }
        builder.addSpacer(8f)
        builder.addSectionHeader("${targetPct}% Exam Eligibility Check")
        when (eligibility.statusKind) {
            1 -> builder.addWrappedParagraph("On Track: Present ${eligibility.attendedDays}/${eligibility.trackedDays} working days. Safe buffer of ${eligibility.safeAbsencesRemaining} upcoming day(s) while staying above $targetPct%.")
            -1 -> builder.addWrappedParagraph("Action Needed: Present ${eligibility.attendedDays}/${eligibility.trackedDays} working days. Attend ${eligibility.neededConsecutivePresent} consecutive school day(s) to reach $targetPct%.")
            else -> builder.addWrappedParagraph("Tracked day counts are awaiting full monthly register sync from school.")
        }
        return builder.build()
    }

    fun writePdfAndShare(
        context: Context,
        fileName: String,
        pdfBytes: ByteArray,
        chooserTitle: String,
        shareSubject: String,
        shareText: String,
    ): Boolean = runCatching {
        val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
        val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            .let { if (it.endsWith(".pdf", ignoreCase = true)) it else "$it.pdf" }
        val targetFile = File(reportsDir, safeName)
        targetFile.writeBytes(pdfBytes)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", targetFile)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, shareSubject)
            putExtra(Intent.EXTRA_TEXT, shareText)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(sendIntent, chooserTitle))
        true
    }.getOrElse {
        runCatching {
            android.widget.Toast.makeText(
                context,
                parentUiStr(
                    false,
                    "PDF साझा करने के लिए कोई समर्थित ऐप उपलब्ध नहीं है।",
                    "No PDF viewer or share app available."
                ),
                android.widget.Toast.LENGTH_SHORT
            ).show()
        }
        false
    }

    internal fun safeAscii(raw: String?, fallback: String): String {
        val input = raw?.trim().orEmpty()
        if (input.isEmpty()) return fallback
        val normalized = input
            .replace("₹", "Rs. ")
            .replace("—", "-")
            .replace("–", "-")
            .replace("•", "*")
            .replace("★", "*")
            .replace("✓", "OK")
            .replace("’", "'")
            .replace("‘", "'")
            .replace("“", "\"")
            .replace("”", "\"")
        val ascii = buildString(normalized.length) {
            normalized.forEach { ch ->
                val code = ch.code
                if (code in 32..126) append(ch)
            }
        }.replace(Regex("\\s+"), " ").trim()
        return ascii.ifBlank { fallback }
    }

    private fun escapePdfLiteral(text: String): String =
        buildString(text.length + 8) {
            text.forEach { ch ->
                when (ch) {
                    '\\' -> append("\\\\")
                    '(' -> append("\\(")
                    ')' -> append("\\)")
                    else -> append(ch)
                }
            }
        }

    private class SimplePdfDocBuilder(
        private val title: String,
        private val subtitle: String,
    ) {
        private val pageStreams = mutableListOf<StringBuilder>()
        private var currentStream = StringBuilder()
        private var cursorY = 740f

        init {
            startNewPage(isFirst = true)
        }

        private fun startNewPage(isFirst: Boolean) {
            if (!isFirst && currentStream.isNotEmpty()) {
                pageStreams.add(currentStream)
                currentStream = StringBuilder()
            }
            // Top dark navy header bar
            currentStream.append("0.07 0.24 0.49 rg\n40 762 515 52 re f\n")
            currentStream.append("1 1 1 rg\n")
            appendText(currentStream, "/F2", 14, 54f, 792f, safeAscii(title, "SCHOOL REPORT"))
            appendText(currentStream, "/F1", 9, 54f, 774f, safeAscii(subtitle, "School Parent Suite").take(92))
            currentStream.append("0.10 0.13 0.18 rg\n")
            cursorY = 736f
        }

        private fun ensureSpace(height: Float) {
            if (cursorY - height < 68f) {
                startNewPage(isFirst = false)
            }
        }

        fun addSectionHeader(label: String) {
            ensureSpace(26f)
            currentStream.append("0.92 0.95 0.99 rg\n40 ").append(cursorY - 5f).append(" 515 20 re f\n")
            currentStream.append("0.07 0.24 0.49 rg\n")
            appendText(currentStream, "/F2", 11, 48f, cursorY, safeAscii(label, "Section").take(76))
            currentStream.append("0.10 0.13 0.18 rg\n")
            cursorY -= 24f
        }

        fun addKeyValue(key: String, value: String) {
            ensureSpace(16f)
            val cleanKey = "${safeAscii(key, "-").take(26)}:"
            val cleanVal = safeAscii(value, "-").take(58)
            appendText(currentStream, "/F2", 10, 48f, cursorY, cleanKey)
            appendText(currentStream, "/F1", 10, 210f, cursorY, cleanVal)
            cursorY -= 16f
        }

        fun addTableRow(col1: String, col2: String, col3: String, bold: Boolean) {
            ensureSpace(16f)
            val font = if (bold) "/F2" else "/F1"
            appendText(currentStream, font, 10, 48f, cursorY, safeAscii(col1, "-").take(34))
            appendText(currentStream, font, 10, 305f, cursorY, safeAscii(col2, "-").take(20))
            appendText(currentStream, font, 10, 445f, cursorY, safeAscii(col3, "-").take(16))
            if (bold) {
                currentStream.append("0.75 0.80 0.88 RG\n40 ").append(cursorY - 4f).append(" m 555 ").append(cursorY - 4f).append(" l S\n")
            }
            cursorY -= 16f
        }

        fun addBodyLine(line: String) {
            ensureSpace(15f)
            appendText(currentStream, "/F1", 10, 48f, cursorY, safeAscii(line, "").take(84))
            cursorY -= 14f
        }

        fun addWrappedParagraph(text: String) {
            val clean = safeAscii(text, "")
            if (clean.isBlank()) return
            val words = clean.split(' ')
            val line = StringBuilder()
            words.forEach { w ->
                if (line.length + w.length + 1 > 80 && line.isNotEmpty()) {
                    addBodyLine(line.toString())
                    line.clear()
                }
                if (line.isNotEmpty()) line.append(' ')
                line.append(w)
            }
            if (line.isNotEmpty()) addBodyLine(line.toString())
        }

        fun addSpacer(points: Float) {
            cursorY -= points
        }

        private fun appendText(sb: StringBuilder, font: String, size: Int, x: Float, y: Float, text: String) {
            sb.append("BT ").append(font).append(' ').append(size).append(" Tf ")
                .append(x).append(' ').append(y).append(" Td (")
                .append(escapePdfLiteral(text))
                .append(") Tj ET\n")
        }

        fun build(): ByteArray {
            if (currentStream.isNotEmpty()) {
                pageStreams.add(currentStream)
            }
            val totalPages = pageStreams.size.coerceAtLeast(1)
            val offsets = mutableListOf<Int>()
            val doc = StringBuilder()
            doc.append("%PDF-1.4\n")

            fun beginObj(id: Int) {
                offsets.add(doc.length)
                doc.append(id).append(" 0 obj\n")
            }

            // 1: Catalog, 2: Pages, 3: F1 Helvetica, 4: F2 Helvetica-Bold
            val firstPageObj = 5
            val pageObjIds = (0 until totalPages).map { firstPageObj + it * 2 }

            beginObj(1)
            doc.append("<< /Type /Catalog /Pages 2 0 R >>\nendobj\n")

            beginObj(2)
            doc.append("<< /Type /Pages /Kids [")
            pageObjIds.forEachIndexed { idx, pid ->
                if (idx > 0) doc.append(' ')
                doc.append(pid).append(" 0 R")
            }
            doc.append("] /Count ").append(totalPages).append(" >>\nendobj\n")

            beginObj(3)
            doc.append("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n")

            beginObj(4)
            doc.append("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold >>\nendobj\n")

            pageStreams.forEachIndexed { idx, stream ->
                // Add footer line on each page
                stream.append("0.75 0.80 0.88 RG\n40 50 m 555 50 l S\n0.40 0.45 0.52 rg\n")
                appendText(stream, "/F1", 8, 48f, 36f, "Generated by School Parent Suite | Page ${idx + 1} of $totalPages")
                val pageId = firstPageObj + idx * 2
                val contentId = pageId + 1
                val streamStr = stream.toString()

                beginObj(pageId)
                doc.append("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] ")
                    .append("/Resources << /Font << /F1 3 0 R /F2 4 0 R >> >> ")
                    .append("/Contents ").append(contentId).append(" 0 R >>\nendobj\n")

                beginObj(contentId)
                doc.append("<< /Length ").append(streamStr.length).append(" >>\nstream\n")
                    .append(streamStr)
                    .append("endstream\nendobj\n")
            }

            val xrefOffset = doc.length
            val objCount = offsets.size + 1
            doc.append("xref\n0 ").append(objCount).append('\n')
            doc.append("0000000000 65535 f \n")
            offsets.forEach { off ->
                doc.append(off.toString().padStart(10, '0')).append(" 00000 n \n")
            }
            doc.append("trailer\n<< /Size ").append(objCount).append(" /Root 1 0 R >>\n")
            doc.append("startxref\n").append(xrefOffset).append("\n%%EOF\n")

            return doc.toString().toByteArray(Charsets.US_ASCII)
        }
    }
}
