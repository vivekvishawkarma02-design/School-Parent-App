package com.example.parent.util

import android.content.Context
import com.example.parent.data.LearningScheduleHelpers
import com.example.parent.model.CalendarItem
import com.example.parent.model.DiaryEntry
import com.example.parent.model.NoticeItem
import com.example.parent.model.Timetable
import com.example.parent.model.i18n.parentUiStr
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets

/**
 * A4 PDF generator for Parent App schedules, weekly homework plans, official circulars,
 * and school calendars. Uses Android PdfDocument with bundled Devanagari font on-device
 * and falls back to pure-Kotlin %PDF-1.4 in headless JVM tests.
 */
object ParentSchedulePdfExports {

    fun buildWeeklyHomeworkPdfBytes(
        childName: String,
        schoolName: String,
        classLabel: String,
        entries: List<DiaryEntry>,
        doneIds: Set<String>,
        context: Context? = null,
        isHindi: Boolean = false,
    ): ByteArray {
        val unicodeTitle = parentUiStr(isHindi, "साप्ताहिक होमवर्क व डायरी योजना", "Weekly Homework & Diary Plan")
        val unicodeSub = schoolName.ifBlank { parentUiStr(isHindi, "स्कूल पेरेंट पोर्टल", "School Parent Portal") }
        val unicodeLines = buildList {
            add("${parentUiStr(isHindi, "छात्र", "Student")}: $childName  |  ${parentUiStr(isHindi, "कक्षा", "Unit")}: ${classLabel.ifBlank { parentUiStr(isHindi, "सामान्य", "General") }}")
            add("${parentUiStr(isHindi, "पूर्ण", "Completed")}: ${entries.count { it.id in doneIds }} / ${entries.size}")
            add("")
            if (entries.isEmpty()) {
                add(parentUiStr(isHindi, "कोई होमवर्क या डायरी प्रविष्टि नहीं मिली।", "No homework or diary entries recorded."))
            } else {
                entries.forEachIndexed { index, item ->
                    val mark = if (item.id in doneIds) {
                        parentUiStr(isHindi, "[पूर्ण]", "[DONE]")
                    } else {
                        parentUiStr(isHindi, "[बाकी]", "[TODO]")
                    }
                    val subject = (if (isHindi) item.subjectHi.ifBlank { item.subjectEn } else item.subjectEn.ifBlank { item.subjectHi }).ifBlank { parentUiStr(isHindi, "सामान्य", "General") }
                    val title = if (isHindi) item.titleHi.ifBlank { item.titleEn } else item.titleEn.ifBlank { item.titleHi }
                    val due = item.dueDate.ifBlank { item.assignedDate }.ifBlank { "-" }
                    add("${index + 1}. $mark [$subject] $title (${parentUiStr(isHindi, "तिथि", "Due")}: $due)")
                    val detail = (if (isHindi) item.descriptionHi.ifBlank { item.descriptionEn } else item.descriptionEn.ifBlank { item.descriptionHi }).trim()
                    if (detail.isNotBlank()) add("   $detail")
                }
            }
        }
        ParentReportPdfGenerator.renderBilingualA4PdfBytes(context, unicodeTitle, unicodeSub, unicodeLines)?.let { return it }

        val lines = mutableListOf<String>()
        lines += "Student: ${asciiSafe(childName)}  |  Unit: ${asciiSafe(classLabel.ifBlank { "General" })}"
        lines += "Completed: ${entries.count { it.id in doneIds }} / ${entries.size}"
        lines += ""
        entries.take(28).forEachIndexed { index, item ->
            val mark = if (item.id in doneIds) "[DONE]" else "[TODO]"
            val subject = asciiSafe(item.subjectEn.ifBlank { item.subjectHi }).ifBlank { "General" }
            val title = asciiSafe(item.titleEn.ifBlank { item.titleHi })
            val due = asciiSafe(item.dueDate.ifBlank { item.assignedDate }).ifBlank { "-" }
            lines += "${index + 1}. $mark [$subject] $title (Due: $due)"
            val detail = asciiSafe(item.descriptionEn.ifBlank { item.descriptionHi }).take(110)
            if (detail.isNotBlank()) lines += "   $detail"
        }
        if (entries.isEmpty()) {
            lines += "No homework or diary entries recorded."
        }
        return renderSimpleA4Pdf(
            title = "Weekly Homework & Diary Plan",
            subtitle = asciiSafe(schoolName.ifBlank { "School Parent Portal" }),
            bodyLines = lines
        )
    }

    fun buildTimetablePdfBytes(
        childName: String,
        schoolName: String,
        classLabel: String,
        timetable: Timetable,
        context: Context? = null,
        isHindi: Boolean = false,
    ): ByteArray {
        val unicodeTitle = parentUiStr(isHindi, "साप्ताहिक कक्षा समय-सारिणी", "Weekly Class Timetable")
        val unicodeSub = schoolName.ifBlank { parentUiStr(isHindi, "स्कूल पेरेंट पोर्टल", "School Parent Portal") }
        val unicodeLines = buildList {
            add("${parentUiStr(isHindi, "छात्र", "Student")}: $childName  |  ${parentUiStr(isHindi, "कक्षा/बैच", "Class/Batch")}: ${classLabel.ifBlank { parentUiStr(isHindi, "सामान्य", "General") }}")
            add("")
            timetable.days.sortedBy { it.day }.forEach { day ->
                add("-- ${LearningScheduleHelpers.dayName(day.day, isHindi = isHindi)} --")
                day.periods.sortedBy { it.n }.forEach { p ->
                    val subj = p.subject.ifBlank { "${parentUiStr(isHindi, "पीरियड", "Period")} ${p.n}" }
                    val breakTag = if (p.breakAfter) parentUiStr(isHindi, " [इसके बाद अंतराल]", " [Break after]") else ""
                    val time = p.time.takeIf { it.isNotBlank() } ?: "-"
                    add("  P${p.n} ($time): $subj$breakTag")
                }
                add("")
            }
        }
        ParentReportPdfGenerator.renderBilingualA4PdfBytes(context, unicodeTitle, unicodeSub, unicodeLines)?.let { return it }

        val lines = mutableListOf<String>()
        lines += "Student: ${asciiSafe(childName)}  |  Class/Batch: ${asciiSafe(classLabel.ifBlank { "General" })}"
        lines += ""
        timetable.days.sortedBy { it.day }.forEach { day ->
            lines += "-- ${LearningScheduleHelpers.dayName(day.day, isHindi = false)} --"
            day.periods.sortedBy { it.n }.forEach { p ->
                val subj = asciiSafe(p.subject).ifBlank { "Period ${p.n}" }
                val breakTag = if (p.breakAfter) " [Break after]" else ""
                val time = asciiSafe(p.time).takeIf { it.isNotBlank() } ?: "-"
                lines += "  P${p.n} ($time): $subj$breakTag"
            }
            lines += ""
        }
        return renderSimpleA4Pdf(
            title = "Weekly Class Timetable",
            subtitle = asciiSafe(schoolName.ifBlank { "School Parent Portal" }),
            bodyLines = lines
        )
    }

    fun buildNoticeCircularPdfBytes(
        childName: String,
        schoolName: String,
        notice: NoticeItem,
        acknowledged: Boolean,
        context: Context? = null,
        isHindi: Boolean = false,
    ): ByteArray {
        val unicodeTitle = parentUiStr(isHindi, "आधिकारिक विद्यालय परिपत्र", "Official School Circular")
        val unicodeSub = schoolName.ifBlank { parentUiStr(isHindi, "स्कूल पेरेंट पोर्टल", "School Parent Portal") }
        val uTitle = if (isHindi) notice.titleHi.ifBlank { notice.titleEn } else notice.titleEn.ifBlank { notice.titleHi }
        val uCategory = (if (isHindi) notice.categoryHi.ifBlank { notice.categoryEn } else notice.categoryEn.ifBlank { notice.categoryHi }).ifBlank { notice.kind }
        val uBody = if (isHindi) notice.bodyHi.ifBlank { notice.bodyEn } else notice.bodyEn.ifBlank { notice.bodyHi }
        val unicodeLines = listOf(
            "${parentUiStr(isHindi, "छात्र", "Student")}: $childName  |  ${parentUiStr(isHindi, "तिथि", "Date")}: ${notice.dateLabel.ifBlank { "-" }}",
            "${parentUiStr(isHindi, "श्रेणी", "Category")}: $uCategory  |  ${parentUiStr(isHindi, "स्थिति", "Status")}: ${if (acknowledged) parentUiStr(isHindi, "अभिभावक द्वारा स्वीकृत", "ACKNOWLEDGED BY PARENT") else parentUiStr(isHindi, "अस्वीकृत / लंबित", "UNACKNOWLEDGED")}",
            "",
            "${parentUiStr(isHindi, "विषय", "Subject")}: $uTitle",
            "",
            uBody,
        )
        ParentReportPdfGenerator.renderBilingualA4PdfBytes(context, unicodeTitle, unicodeSub, unicodeLines)?.let { return it }

        val lines = mutableListOf<String>()
        val titleText = asciiSafe(notice.titleEn.ifBlank { notice.titleHi })
        val categoryText = asciiSafe(notice.categoryEn.ifBlank { notice.categoryHi }).ifBlank { notice.kind }
        val dateText = asciiSafe(notice.dateLabel).ifBlank { "-" }
        val bodyText = asciiSafe(notice.bodyEn.ifBlank { notice.bodyHi })
        lines += "Student: ${asciiSafe(childName)}  |  Date: $dateText"
        lines += "Category: $categoryText  |  Status: ${if (acknowledged) "ACKNOWLEDGED BY PARENT" else "UNACKNOWLEDGED"}"
        lines += ""
        lines += "Subject: $titleText"
        lines += ""
        wrapAscii(bodyText, 82).forEach { lines += it }
        return renderSimpleA4Pdf(
            title = "Official School Circular",
            subtitle = asciiSafe(schoolName.ifBlank { "School Parent Portal" }),
            bodyLines = lines
        )
    }

    fun buildCalendarPdfBytes(
        childName: String,
        schoolName: String,
        items: List<CalendarItem>,
        context: Context? = null,
        isHindi: Boolean = false,
    ): ByteArray {
        val unicodeTitle = parentUiStr(isHindi, "शैक्षणिक व अवकाश कैलेंडर", "Academic & Holiday Calendar")
        val unicodeSub = schoolName.ifBlank { parentUiStr(isHindi, "स्कूल पेरेंट पोर्टल", "School Parent Portal") }
        val unicodeLines = buildList {
            add("${parentUiStr(isHindi, "छात्र", "Student")}: $childName  |  ${parentUiStr(isHindi, "सूचीबद्ध कार्यक्रम", "Events Listed")}: ${items.size}")
            add("")
            if (items.isEmpty()) {
                add(parentUiStr(isHindi, "चुने गए फ़िल्टर के लिए कोई कैलेंडर कार्यक्रम उपलब्ध नहीं है।", "No calendar events available for selected filter."))
            } else {
                items.sortedBy { it.dateIso }.forEach { item ->
                    val endPart = item.endDateIso?.takeIf { it.isNotBlank() && it != item.dateIso }?.let { " – $it" }.orEmpty()
                    add("${item.dateIso}$endPart [${item.kind.name}] - ${item.title}")
                }
            }
        }
        ParentReportPdfGenerator.renderBilingualA4PdfBytes(context, unicodeTitle, unicodeSub, unicodeLines)?.let { return it }

        val lines = mutableListOf<String>()
        lines += "Student: ${asciiSafe(childName)}  |  Events Listed: ${items.size}"
        lines += ""
        items.sortedBy { it.dateIso }.take(34).forEach { item ->
            val endPart = item.endDateIso?.takeIf { it.isNotBlank() && it != item.dateIso }?.let { " to $it" }.orEmpty()
            lines += "${item.dateIso}$endPart [${item.kind.name}] - ${asciiSafe(item.title)}"
        }
        if (items.isEmpty()) {
            lines += "No calendar events available for selected filter."
        }
        return renderSimpleA4Pdf(
            title = "Academic & Holiday Calendar",
            subtitle = asciiSafe(schoolName.ifBlank { "School Parent Portal" }),
            bodyLines = lines
        )
    }

    private fun asciiSafe(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw.trim()) {
            if (ch.code in 32..126) sb.append(ch) else sb.append(' ')
        }
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }

    private fun wrapAscii(text: String, maxChars: Int): List<String> {
        if (text.isBlank()) return emptyList()
        val out = mutableListOf<String>()
        var current = StringBuilder()
        for (word in text.split(' ')) {
            if (current.length + word.length + 1 > maxChars && current.isNotEmpty()) {
                out += current.toString()
                current = StringBuilder(word)
            } else {
                if (current.isNotEmpty()) current.append(' ')
                current.append(word)
            }
        }
        if (current.isNotEmpty()) out += current.toString()
        return out
    }

    private fun pdfEscape(text: String): String =
        asciiSafe(text).replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)")

    private fun renderSimpleA4Pdf(
        title: String,
        subtitle: String,
        bodyLines: List<String>
    ): ByteArray {
        val allWrapped = mutableListOf<Pair<Int, String>>()
        allWrapped += 16 to pdfEscape(title)
        allWrapped += 11 to pdfEscape(subtitle)
        allWrapped += 10 to ""
        bodyLines.forEach { line ->
            if (line.isBlank()) {
                allWrapped += 10 to ""
            } else {
                wrapAscii(line, 86).forEach { w -> allWrapped += 10 to pdfEscape(w) }
            }
        }

        val pageChunks = allWrapped.chunked(48).ifEmpty { listOf(listOf(16 to pdfEscape(title))) }
        val objects = mutableListOf<String>()

        // Obj 1: Catalog, Obj 2: Pages, Obj 3: Font
        val pageIds = pageChunks.indices.map { 4 + it * 2 }
        objects += "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n"
        objects += "2 0 obj\n<< /Type /Pages /Kids [${pageIds.joinToString(" ") { "$it 0 R" }}] /Count ${pageIds.size} >>\nendobj\n"
        objects += "3 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n"

        pageChunks.forEachIndexed { pageIdx, lines ->
            val pageObjId = 4 + pageIdx * 2
            val contentObjId = pageObjId + 1
            val contentBuilder = StringBuilder("BT\n")
            var y = 790
            lines.forEach { (fontSize, escapedText) ->
                contentBuilder.append("/F1 $fontSize Tf\n")
                contentBuilder.append("1 0 0 1 42 $y Tm\n")
                contentBuilder.append("($escapedText) Tj\n")
                y -= (fontSize + 5)
            }
            contentBuilder.append("ET\n")
            val contentBytes = contentBuilder.toString().toByteArray(StandardCharsets.US_ASCII)
            objects += "$pageObjId 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 3 0 R >> >> /Contents $contentObjId 0 R >>\nendobj\n"
            objects += "$contentObjId 0 obj\n<< /Length ${contentBytes.size} >>\nstream\n${String(contentBytes, StandardCharsets.US_ASCII)}endstream\nendobj\n"
        }

        val out = ByteArrayOutputStream()
        out.write("%PDF-1.4\n".toByteArray(StandardCharsets.US_ASCII))
        val offsets = mutableListOf<Int>()
        objects.forEach { obj ->
            offsets += out.size()
            out.write(obj.toByteArray(StandardCharsets.US_ASCII))
        }
        val xrefStart = out.size()
        out.write("xref\n0 ${objects.size + 1}\n0000000000 65535 f \n".toByteArray(StandardCharsets.US_ASCII))
        offsets.forEach { offset ->
            out.write(String.format(java.util.Locale.US, "%010d 00000 n \n", offset).toByteArray(StandardCharsets.US_ASCII))
        }
        out.write(
            ("trailer\n<< /Size ${objects.size + 1} /Root 1 0 R >>\nstartxref\n$xrefStart\n%%EOF\n")
                .toByteArray(StandardCharsets.US_ASCII)
        )
        return out.toByteArray()
    }
}
