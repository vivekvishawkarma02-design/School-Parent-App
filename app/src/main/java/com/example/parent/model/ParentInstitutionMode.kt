package com.example.parent.model

import com.example.parent.model.i18n.parentUiStr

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
        SCHOOL -> parentUiStr(isHindi, "कक्षा", "Class")
        ACADEMY -> parentUiStr(isHindi, "सेमेस्टर / प्रोग्राम", "Program")
        COACHING -> parentUiStr(isHindi, "बैच", "Batch")
    }

    fun resultsHeading(isHindi: Boolean): String = when (this) {
        SCHOOL -> parentUiStr(isHindi, "परीक्षा परिणाम", "Exam Results")
        ACADEMY -> parentUiStr(isHindi, "सेमेस्टर परिणाम व ट्रांसक्रिप्ट", "Semester Results & Transcripts")
        COACHING -> parentUiStr(isHindi, "टेस्ट सीरीज़ व बैच परिणाम", "Test Series & Batch Results")
    }

    fun homeworkHeading(isHindi: Boolean): String = when (this) {
        SCHOOL -> parentUiStr(isHindi, "होमवर्क व डायरी", "Homework & Diary")
        ACADEMY -> parentUiStr(isHindi, "असाइनमेंट व नोट्स", "Assignments & Notes")
        COACHING -> parentUiStr(isHindi, "डीपीपी व अभ्यास शीट", "DPP & Practice Sheets")
    }

    fun reportCardTitle(isHindi: Boolean): String = when (this) {
        SCHOOL -> parentUiStr(isHindi, "आधिकारिक प्रगति रिपोर्ट कार्ड", "Official Progress Report Card")
        ACADEMY -> parentUiStr(isHindi, "आधिकारिक एकेडमिक ट्रांसक्रिप्ट", "Official Academic Transcript")
        COACHING -> parentUiStr(isHindi, "आधिकारिक बैच प्रगति रिपोर्ट", "Official Batch Progress Report")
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
                    childNames = items.map { parentUiStr(isHindi, it.child.nameHi, it.child.nameEn) },
                    count = items.size
                )
            }
    }
}
