package com.example.parent.model

import android.net.Uri
import java.security.MessageDigest
import java.util.Locale
import com.example.parent.model.i18n.parentUiStr

data class ParentSubjectInsight(
    val subjectLabel: String,
    val averagePercentage: Double,
    val examsCount: Int,
)

data class ParentSubjectProgression(
    val subjectLabel: String,
    val latestScorePct: Double,
    val previousScorePct: Double,
    val deltaPct: Double,
    val latestMarksLabel: String,
)

data class ParentAcademicInsight(
    val averagePercentage: Double,
    val bestPercentage: Double,
    val improvementDelta: Double?,
    val strongestSubject: ParentSubjectInsight?,
    val focusSubject: ParentSubjectInsight?,
    val subjectBreakdown: List<ParentSubjectInsight>,
)

enum class FocusTimerPreset(
    val minutes: Int,
    val labelEn: String,
    val labelHi: String,
) {
    QUICK_15(15, "15 min Sprint", "15 मि. अभ्यास"),
    POMODORO_25(25, "25 min Focus", "25 मि. फ़ोकस"),
    DEEP_45(45, "45 min Deep Study", "45 मि. गहन अध्ययन"),
}

data class RevisionFlashcard(
    val id: String,
    val subject: String,
    val questionEn: String,
    val answerEn: String,
    val questionHi: String,
    val answerHi: String,
)

/**
 * Pure-Kotlin analytics, revision flashcards, focus timer presets, UPI deep-link builder,
 * and deterministic daily Campus Gate Pickup code matching Main App's `SuiteErpInsightsEngine`.
 */
object ParentAnalyticsAndFocusEngine {

    val defaultFlashcards: List<RevisionFlashcard> = listOf(
        RevisionFlashcard(
            id = "math_pyth",
            subject = "Maths",
            questionEn = "What is the Pythagorean theorem for a right triangle?",
            answerEn = "a² + b² = c², where c is the hypotenuse opposite the 90° angle.",
            questionHi = "समकोण त्रिभुज के लिए पाइथागोरस प्रमेय क्या है?",
            answerHi = "a² + b² = c², जहाँ c समकोण के सामने वाला कर्ण है।",
        ),
        RevisionFlashcard(
            id = "sci_photo",
            subject = "Science",
            questionEn = "Which gas do plants absorb during photosynthesis?",
            answerEn = "Carbon dioxide (CO₂), releasing oxygen (O₂) using sunlight and chlorophyll.",
            questionHi = "प्रकाश संश्लेषण में पौधे कौन सी गैस ग्रहण करते हैं?",
            answerHi = "कार्बन डाइऑक्साइड (CO₂) लेते हैं और ऑक्सीजन (O₂) छोड़ते हैं।",
        ),
        RevisionFlashcard(
            id = "eng_tense",
            subject = "English",
            questionEn = "Difference between 'their', 'there', and 'they're'?",
            answerEn = "'Their' = belonging to them, 'there' = place, 'they're' = they are.",
            questionHi = "'Their', 'There' और 'They're' में अंतर?",
            answerHi = "'Their' = उनका, 'There' = वहाँ, 'They're' = वे हैं।",
        ),
        RevisionFlashcard(
            id = "exam_recall",
            subject = "Study Skill",
            questionEn = "What is Active Recall?",
            answerEn = "Closing your book and writing/speaking key answers from memory to double retention.",
            questionHi = "एक्टिव रिकॉल (Active Recall) क्या है?",
            answerHi = "किताब बंद करके मुख्य बातें याद कर के बोलना या लिखना।",
        ),
    )

    fun computeAcademicInsight(results: List<ExamResult>, isHindi: Boolean): ParentAcademicInsight? {
        if (results.isEmpty()) return null
        val validPercents = results.mapNotNull { it.percentage.takeIf { p -> p.isFinite() && p >= 0.0 } }
        val avgPct = if (validPercents.isNotEmpty()) validPercents.average().coerceIn(0.0, 100.0) else 0.0
        val bestPct = if (validPercents.isNotEmpty()) validPercents.max().coerceIn(0.0, 100.0) else 0.0
        val delta = if (validPercents.size >= 2) {
            validPercents.first() - validPercents.last()
        } else {
            null
        }

        val subjectAcc = mutableMapOf<String, Pair<Double, Int>>()
        for (exam in results) {
            for (sub in exam.subjects) {
                if (sub.maxMarks <= 0) continue
                val pct = ((sub.obtained / sub.maxMarks.toDouble()) * 100.0).coerceIn(0.0, 100.0)
                val label = (parentUiStr(isHindi, sub.subjectHi, sub.subjectEn))
                    .ifBlank { sub.subjectEn.ifBlank { sub.subjectHi } }
                    .ifBlank { "Subject" }
                val cur = subjectAcc[label] ?: (0.0 to 0)
                subjectAcc[label] = (cur.first + pct) to (cur.second + 1)
            }
        }

        val breakdown = subjectAcc.map { (name, pair) ->
            ParentSubjectInsight(
                subjectLabel = name,
                averagePercentage = pair.first / pair.second.toDouble(),
                examsCount = pair.second,
            )
        }.sortedByDescending { it.averagePercentage }

        return ParentAcademicInsight(
            averagePercentage = avgPct,
            bestPercentage = bestPct,
            improvementDelta = delta,
            strongestSubject = breakdown.firstOrNull(),
            focusSubject = breakdown.minByOrNull { it.averagePercentage }?.takeIf { breakdown.size >= 2 || it.averagePercentage < 75.0 },
            subjectBreakdown = breakdown,
        )
    }

    fun computeSubjectProgression(
        results: List<ExamResult>,
        isHindi: Boolean,
    ): List<ParentSubjectProgression> {
        if (results.size < 2) return emptyList()
        val latest = results[0]
        val previous = results[1]
        val prevByKey = mutableMapOf<String, Double>()
        for (sub in previous.subjects) {
            if (sub.maxMarks <= 0 || !sub.obtained.isFinite()) continue
            val key = sub.subjectEn.ifBlank { sub.subjectHi }.trim().lowercase(Locale.US)
            if (key.isEmpty()) continue
            prevByKey[key] = ((sub.obtained / sub.maxMarks.toDouble()) * 100.0).coerceIn(0.0, 100.0)
        }
        return latest.subjects.mapNotNull { sub ->
            if (sub.maxMarks <= 0 || !sub.obtained.isFinite()) return@mapNotNull null
            val key = sub.subjectEn.ifBlank { sub.subjectHi }.trim().lowercase(Locale.US)
            val prevPct = prevByKey[key] ?: return@mapNotNull null
            val latestPct = ((sub.obtained / sub.maxMarks.toDouble()) * 100.0).coerceIn(0.0, 100.0)
            val label = (parentUiStr(isHindi, sub.subjectHi, sub.subjectEn))
                .ifBlank { sub.subjectEn.ifBlank { sub.subjectHi } }
                .ifBlank { "Subject" }
            val marksText = "${sub.obtained.let { if (it % 1.0 == 0.0) it.toInt().toString() else String.format(Locale.US, "%.1f", it) }}/${sub.maxMarks}"
            ParentSubjectProgression(
                subjectLabel = label,
                latestScorePct = latestPct,
                previousScorePct = prevPct,
                deltaPct = latestPct - prevPct,
                latestMarksLabel = marksText,
            )
        }
    }

    fun buildShareableInsightText(
        insight: ParentAcademicInsight,
        examCount: Int,
        isHindi: Boolean,
    ): String = buildString {
        appendLine(parentUiStr(isHindi, "छात्र प्रदर्शन विश्लेषण", "Student Subject Insight Summary"))
        appendLine(
            "${if (isHindi) "औसत" else "Average"}: ${String.format(Locale.US, "%.1f", insight.averagePercentage)}% | " +
                "${if (isHindi) "सर्वश्रेष्ठ" else "Best"}: ${String.format(Locale.US, "%.1f", insight.bestPercentage)}% ($examCount ${if (isHindi) "परीक्षाएँ" else "exams"})"
        )
        insight.strongestSubject?.let { s ->
            appendLine("${if (isHindi) "सबसे मज़बूत विषय" else "Strongest"}: ${s.subjectLabel} (${String.format(Locale.US, "%.0f", s.averagePercentage)}%)")
        }
        insight.focusSubject?.let { f ->
            appendLine("${if (isHindi) "अभ्यास योग्य विषय" else "Needs Focus"}: ${f.subjectLabel} (${String.format(Locale.US, "%.0f", f.averagePercentage)}%)")
        }
    }.trim()

    fun formatCountdownMmSs(remainingSeconds: Int): String {
        val safe = remainingSeconds.coerceAtLeast(0)
        return String.format(Locale.US, "%02d:%02d", safe / 60, safe % 60)
    }

    /**
     * Deterministic display reference matching Main App's `SuiteErpInsightsEngine.buildCampusGatePassCode`.
     * Treat as a convenience reference code only — verify identity/pickup separately at the gate.
     */
    fun buildCampusGatePassCode(studentKey: String, dateIso: String): String {
        val seed = "${studentKey.trim().uppercase(Locale.US)}|${dateIso.trim()}"
        val digest = MessageDigest.getInstance("SHA-256").digest(seed.toByteArray(Charsets.UTF_8))
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val code = buildString(4) {
            for (i in 0 until 4) {
                val b = digest[i].toInt() and 0xFF
                append(alphabet[b % alphabet.length])
            }
        }
        return "GP-$code"
    }

    private val upiVpaRegex = Regex("^[A-Za-z0-9._-]{2,256}@[A-Za-z][A-Za-z0-9.-]{1,63}$")

    fun buildUpiPaymentUriString(
        upiVpa: String,
        payeeName: String,
        amountRupees: Int,
        transactionNote: String,
    ): String? {
        val cleanVpa = upiVpa.trim()
        if (!upiVpaRegex.matches(cleanVpa) || cleanVpa.contains("..")) return null
        val safePayee = Uri.encode(payeeName.trim().ifBlank { "School Fee Desk" })
        val safeNote = Uri.encode(transactionNote.trim().ifBlank { "School Fee Payment" }.take(60))
        val amountParam = if (amountRupees > 0) "&am=${amountRupees}.00" else ""
        return "upi://pay?pa=${Uri.encode(cleanVpa)}&pn=$safePayee$amountParam&cu=INR&tn=$safeNote"
    }
}
