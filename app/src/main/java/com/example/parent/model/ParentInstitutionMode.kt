package com.example.parent.model

/**
 * Operating mode selected by the parent or auto-detected from synced child batches:
 * - [SCHOOL]: K-12 classes, sections, homework, and exam report cards.
 * - [COACHING]: Coaching institute / academy batches, tracks, and test series progress.
 */
enum class ParentInstitutionMode(
    val wireValue: String,
    val labelEn: String,
    val labelHi: String
) {
    SCHOOL("school", "School", "स्कूल"),
    COACHING("coaching", "Coaching / Academy", "कोचिंग / एकेडमी");

    companion object {
        fun fromWire(raw: String?): ParentInstitutionMode? = when (raw?.trim()?.lowercase()) {
            "school" -> SCHOOL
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

    fun resolve(
        explicitOverride: ParentInstitutionMode?,
        children: List<ChildSummary>
    ): ParentInstitutionMode {
        if (explicitOverride != null) return explicitOverride
        val hasCoachingSignature = children.any { summary ->
            val combined = listOf(
                summary.child.className,
                summary.child.section,
                summary.child.schoolLabelEn,
                summary.child.schoolLabelHi
            ).joinToString(" ").lowercase()
            coachingKeywords.any { kw -> combined.contains(kw) }
        }
        return if (hasCoachingSignature) ParentInstitutionMode.COACHING else ParentInstitutionMode.SCHOOL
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
