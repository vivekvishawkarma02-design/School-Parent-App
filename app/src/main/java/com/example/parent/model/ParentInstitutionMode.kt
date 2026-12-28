package com.example.parent.model

/**
 * Operating mode selected by the parent or auto-detected from synced child batches:
 * - [SCHOOL]: K-12 classes, sections, homework, and exam report cards.
 * - [ACADEMY]: Academic institute programs, semesters, wings, and transcripts.
 * - [COACHING]: Coaching institute batches, tracks, and test series progress.
 */
enum class ParentInstitutionMode(
    val wireValue: String,
    val labelEn: String,
    val labelHi: String
) {
    SCHOOL("school", "School", "स्कूल"),
    ACADEMY("academy", "Academic Institute", "एकेडमिक संस्थान"),
    COACHING("coaching", "Coaching / Batch", "कोचिंग / बैच");

    fun unitLabel(isHindi: Boolean): String = when (this) {
        SCHOOL -> if (isHindi) "कक्षा" else "Class"
        ACADEMY -> if (isHindi) "सेमेस्टर / प्रोग्राम" else "Program"
        COACHING -> if (isHindi) "बैच" else "Batch"
    }

    fun resultsHeading(isHindi: Boolean): String = when (this) {
        SCHOOL -> if (isHindi) "परीक्षा परिणाम" else "Exam Results"
        ACADEMY -> if (isHindi) "सेमेस्टर परिणाम व ट्रांसक्रिप्ट" else "Semester Results & Transcripts"
        COACHING -> if (isHindi) "टेस्ट सीरीज़ व बैच परिणाम" else "Test Series & Batch Results"
    }

    fun homeworkHeading(isHindi: Boolean): String = when (this) {
        SCHOOL -> if (isHindi) "होमवर्क व डायरी" else "Homework & Diary"
        ACADEMY -> if (isHindi) "असाइनमेंट व नोट्स" else "Assignments & Notes"
        COACHING -> if (isHindi) "डीपीपी व अभ्यास शीट" else "DPP & Practice Sheets"
    }

    fun reportCardTitle(isHindi: Boolean): String = when (this) {
        SCHOOL -> if (isHindi) "आधिकारिक प्रगति रिपोर्ट कार्ड" else "Official Progress Report Card"
        ACADEMY -> if (isHindi) "आधिकारिक एकेडमिक ट्रांसक्रिप्ट" else "Official Academic Transcript"
        COACHING -> if (isHindi) "आधिकारिक बैच प्रगति रिपोर्ट" else "Official Batch Progress Report"
    }

    companion object {
        fun fromWire(raw: String?): ParentInstitutionMode? = when (raw?.trim()?.lowercase()) {
            "school" -> SCHOOL
            "academy", "academic" -> ACADEMY
            "coaching" -> COACHING
            else -> null
        }
    }
}

data class ParentBatchGroupSummary(
    val trackName: String,
    val childNames: List<String>,
    val count: Int
)

object ParentInstitutionModeResolver {
    private val coachingKeywords = listOf(
        "batch", "jee", "neet", "foundation ", "ssc", "test series", "crash", "dropper", "coaching"
    )
    private val academyKeywords = listOf(
        "academy", "semester", "wing", "diploma", "polytechnic", "program"
    )

    fun resolve(
        explicitOverride: ParentInstitutionMode?,
        children: List<ChildSummary>
    ): ParentInstitutionMode {
        if (explicitOverride != null) return explicitOverride
        val combinedAll = children.joinToString(" ") { summary ->
            listOf(
                summary.child.className,
                summary.child.section,
                summary.child.schoolLabelEn,
                summary.child.schoolLabelHi
            ).joinToString(" ").lowercase()
        }
        if (coachingKeywords.any { kw -> combinedAll.contains(kw) }) {
            return ParentInstitutionMode.COACHING
        }
        if (academyKeywords.any { kw -> combinedAll.contains(kw) }) {
            return ParentInstitutionMode.ACADEMY
        }
        return ParentInstitutionMode.SCHOOL
    }

    fun groupChildrenByBatchOrClass(
        children: List<ChildSummary>,
        isHindi: Boolean
    ): List<ParentBatchGroupSummary> {
        return children
            .groupBy { summary ->
                val unit = summary.child.className.trim().ifBlank { "General" }
                val sub = summary.child.section.trim()
                if (sub.isNotBlank()) "$unit · $sub" else unit
            }
            .map { (track, items) ->
                ParentBatchGroupSummary(
                    trackName = track,
                    childNames = items.map { if (isHindi) it.child.nameHi else it.child.nameEn },
                    count = items.size
                )
            }
    }
}
