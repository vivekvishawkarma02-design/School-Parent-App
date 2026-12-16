package com.example.parent.data

import com.example.parent.model.CalendarItem
import com.example.parent.model.CalendarKind
import com.example.parent.model.DiaryEntry
import com.example.parent.model.DiaryKind
import com.example.parent.model.Timetable
import com.example.parent.model.TimetableDay
import com.example.parent.model.TimetablePeriod
import java.util.Calendar
import java.util.Locale

/**
 * Sample demo data builders for Timetable, School Calendar, and 60-entry Homework/Diary.
 * Dates anchor dynamically around [anchorNowMs] in IST so Demo Mode always displays rich
 * Today / Tomorrow / Overdue / This Week / Later / Past buckets regardless of run date.
 */
object DemoLearningData {

    fun buildTimetable(childId: String, anchorNowMs: Long = System.currentTimeMillis()): Timetable {
        val updatedAt = anchorNowMs - 3_600_000L
        return if (childId == "child_2") {
            val weekSubjects = listOf(
                listOf("English", "Mathematics", "EVS", "Hindi", "Drawing"),
                listOf("Hindi", "Mathematics", "English", "Computer", "EVS"),
                listOf("Mathematics", "EVS", "Hindi", "English", "Music"),
                listOf("English", "Hindi", "Mathematics", "EVS", "Sports"),
                listOf("Mathematics", "English", "EVS", "Hindi", "Library"),
            )
            Timetable(
                updatedAtMs = updatedAt,
                days = weekSubjects.mapIndexed { idx, subjects ->
                    TimetableDay(
                        day = idx + 1,
                        periods = buildStandardPeriods(subjects, isJunior = true),
                    )
                },
            )
        } else {
            val monToSat = listOf(
                listOf("Mathematics", "Science", "English", "Hindi", "Social Studies", "Computer", "Sports"),
                listOf("Science", "Mathematics", "Hindi", "English", "Sanskrit", "Mathematics Lab", "Library"),
                listOf("English", "Social Studies", "Mathematics", "Science", "Hindi", "Computer", "Art"),
                listOf("Mathematics", "Science", "English", "Social Studies", "Hindi", "GK", "Sports"),
                listOf("Hindi", "Mathematics", "Science", "English", "Sanskrit", "Social Studies", "Coding Club"),
                listOf("Mathematics", "Science", "English", "Art & Craft", "Class Assembly"),
            )
            Timetable(
                updatedAtMs = updatedAt,
                days = monToSat.mapIndexed { idx, subjects ->
                    TimetableDay(
                        day = idx + 1,
                        periods = buildStandardPeriods(subjects, isJunior = false),
                    )
                },
            )
        }
    }

    private fun buildStandardPeriods(subjects: List<String>, isJunior: Boolean): List<TimetablePeriod> {
        val slots = if (isJunior) {
            listOf("08:30-09:10", "09:10-09:50", "09:50-10:30", "10:50-11:30", "11:30-12:10")
        } else {
            listOf(
                "08:30-09:10",
                "09:10-09:50",
                "09:50-10:30",
                "10:50-11:30",
                "11:30-12:10",
                "12:35-13:15",
                "13:15-13:55",
            )
        }
        return subjects.take(slots.size).mapIndexed { idx, subj ->
            TimetablePeriod(
                n = idx + 1,
                subject = subj,
                time = slots[idx],
                breakAfter = (idx == 2 || (!isJunior && idx == 4)),
            )
        }
    }

    fun buildCalendar(childId: String, anchorNowMs: Long = System.currentTimeMillis()): List<CalendarItem> {
        fun isoOffset(daysOffset: Int): String {
            val cal = Calendar.getInstance(com.example.parent.ui.theme.ParentDisplayFormatters.IST_TIME_ZONE).apply {
                timeInMillis = anchorNowMs
                add(Calendar.DAY_OF_MONTH, daysOffset)
            }
            return String.format(
                Locale.US,
                "%04d-%02d-%02d",
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH),
            )
        }

        if (childId == "child_2") {
            return listOf(
                CalendarItem(
                    dateIso = isoOffset(3),
                    title = "Class 3 Story Recitation Day",
                    kind = CalendarKind.EVENT,
                ),
                CalendarItem(
                    dateIso = isoOffset(9),
                    title = "Monthly Unit Assessment",
                    kind = CalendarKind.EXAM,
                ),
            )
        }

        return listOf(
            CalendarItem(
                dateIso = isoOffset(-9),
                title = "Inter-House Sports Meet",
                kind = CalendarKind.EVENT,
            ),
            CalendarItem(
                dateIso = isoOffset(-3),
                title = "Science Lab Exhibition",
                kind = CalendarKind.OTHER,
            ),
            CalendarItem(
                dateIso = isoOffset(0),
                title = "Winter Assembly & House Check",
                kind = CalendarKind.EVENT,
            ),
            CalendarItem(
                dateIso = isoOffset(2),
                title = "Half-Yearly Parent-Teacher Meeting",
                kind = CalendarKind.PTM,
            ),
            CalendarItem(
                dateIso = isoOffset(4),
                endDateIso = isoOffset(6),
                title = "Unit Test Series (Cycle 2)",
                kind = CalendarKind.EXAM,
            ),
            CalendarItem(
                dateIso = isoOffset(10),
                title = "Winter Break Holiday",
                endDateIso = isoOffset(14),
                kind = CalendarKind.HOLIDAY,
            ),
            CalendarItem(
                dateIso = isoOffset(18),
                title = "Annual Mathematics Quiz",
                kind = CalendarKind.OTHER,
            ),
        )
    }

    fun buildDiaryEntries60(childId: String, anchorNowMs: Long = System.currentTimeMillis()): List<DiaryEntry> {
        fun isoOffset(daysOffset: Int): String {
            val cal = Calendar.getInstance(com.example.parent.ui.theme.ParentDisplayFormatters.IST_TIME_ZONE).apply {
                timeInMillis = anchorNowMs
                add(Calendar.DAY_OF_MONTH, daysOffset)
            }
            return String.format(
                Locale.US,
                "%04d-%02d-%02d",
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH),
            )
        }

        if (childId != "child_1") {
            return listOf(
                DiaryEntry(
                    id = "diary_2_1",
                    subjectHi = "अंग्रेज़ी",
                    subjectEn = "English",
                    titleHi = "कहानी पठन एवं 5 नए शब्द",
                    titleEn = "Story Reading & 5 New Words",
                    descriptionHi = "रीडर पुस्तक से पाठ 5 पढ़ें और 5 नए शब्दों का वाक्य में प्रयोग लिखें।",
                    descriptionEn = "Read Lesson 5 from the reader book and make sentences with 5 new words.",
                    assignedDate = isoOffset(-1),
                    dueDate = isoOffset(0),
                    kind = DiaryKind.HOMEWORK,
                ),
                DiaryEntry(
                    id = "diary_2_2",
                    subjectHi = "गणित",
                    subjectEn = "Mathematics",
                    titleHi = "12 और 13 का पहाड़ा याद करें",
                    titleEn = "Revise Tables of 12 & 13",
                    descriptionHi = "12 व 13 का पहाड़ा कॉपी में दो बार लिखें और मौखिक अभ्यास करें।",
                    descriptionEn = "Write multiplication tables of 12 and 13 twice in your notebook and practice orally.",
                    assignedDate = isoOffset(-2),
                    dueDate = isoOffset(1),
                    kind = DiaryKind.HOMEWORK,
                ),
            )
        }

        val subjects = listOf(
            "गणित" to "Mathematics",
            "विज्ञान" to "Science",
            "हिंदी" to "Hindi",
            "अंग्रेज़ी" to "English",
            "सामाजिक विज्ञान" to "Social Studies",
            "कंप्यूटर" to "Computer",
        )

        val entries = ArrayList<DiaryEntry>(60)
        // First 6 entries ensure Overdue, Due Today, Due Tomorrow, and This Week are prominently covered
        val curatedDueOffsets = listOf(-1, 0, 0, 1, 3, 5)
        val curatedDetails = listOf(
            QuadInfo(
                "अभ्यास 7.2 के प्रश्न 1 से 6",
                "Exercise 7.2 Questions 1 to 6",
                "HW: भिन्न और दशमलव अध्याय से प्रश्न 1 से 6 तक कॉपी में हल करके लाएँ। • CW: उदाहरण 1–3 कक्षा में हल किए गए।",
                "HW: Solve questions 1 to 6 from Fractions & Decimals in your notebook. • CW: Examples 1–3 solved in class.",
            ),
            QuadInfo(
                "पौधों के भागों का नामांकित चित्र",
                "Labeled Diagram of Plant Parts",
                "प्रैक्टिकल कॉपी में पौधे के मुख्य भागों का नामांकित चित्र बनाकर रंग भरें और दो कार्य लिखें।",
                "Draw and label a neat diagram of plant parts in your practical notebook and write two functions.",
            ),
            QuadInfo(
                "पाठ 8 सुलेख और शब्दार्थ",
                "Chapter 8 Handwriting & Meanings",
                "एक पृष्ठ सुंदर सुलेख लिखें तथा पाठ 8 के कठिन शब्दों के अर्थ याद करके आएँ।",
                "Write one page of neat Hindi handwriting and revise word meanings from Chapter 8.",
            ),
            QuadInfo(
                "दैनिक संवाद और अनुच्छेद लेखन",
                "Paragraph Writing & Vocabulary",
                "HW: अपने प्रिय मौसम पर 8 वाक्य लिखें और 5 नए शब्द याद करें। • CW: यूनिट 6 पठन पूर्ण।",
                "HW: Write 8 lines on your favourite season and learn 5 vocabulary words. • CW: Unit 6 reading completed.",
            ),
            QuadInfo(
                "प्रारंभिक नगर — मानचित्र अभ्यास",
                "Earliest Cities — Map Practice",
                "वर्कबुक पृष्ठ 24 पर प्रमुख पुरातात्विक स्थलों को दर्शाएँ और दो विशेषताएँ लिखें।",
                "Mark major archaeological sites on Workbook page 24 and note two key features.",
            ),
            QuadInfo(
                "स्प्रेडशीट फ़ॉर्मूला वर्कशीट",
                "Spreadsheet Formula Worksheet",
                "कंप्यूटर प्रयोगशाला नोट में SUM और AVERAGE सूत्र के दो उदाहरण लिखकर लाएँ।",
                "Write two examples each of SUM and AVERAGE formulas in your computer lab notebook.",
            ),
        )

        for (idx in 0 until 60) {
            val (subjHi, subjEn) = subjects[idx % subjects.size]
            val isNote = idx % 7 == 6
            val dueOffset = when {
                idx < curatedDueOffsets.size -> curatedDueOffsets[idx]
                idx < 10 -> (idx - 4) // mix of +2..+5
                else -> 8 - idx // spans past / older history across 60 entries
            }
            val assignedOffset = dueOffset - 2
            val titlePair = if (idx < curatedDetails.size) {
                curatedDetails[idx]
            } else {
                val chapterNum = (idx / subjects.size) + 1
                QuadInfo(
                    "$subjHi • कार्यपत्रक $chapterNum",
                    "$subjEn • Worksheet $chapterNum",
                    if (isNote) {
                        "कक्षा सूचना: कृपया अगले पीरियड में प्रैक्टिकल फाइल और ज्योमेट्री सामग्री साथ लाएँ।"
                    } else {
                        "HW: अध्याय $chapterNum के अभ्यास प्रश्न ${idx % 5 + 1} से ${idx % 5 + 4} हल करें। • CW: मुख्य बिंदु दोहराए गए।"
                    },
                    if (isNote) {
                        "Class note: Bring practical file and geometry kit for the upcoming lab activity."
                    } else {
                        "HW: Complete Chapter $chapterNum practice questions ${idx % 5 + 1} to ${idx % 5 + 4}. • CW: Key concepts revised."
                    },
                )
            }
            entries += DiaryEntry(
                id = "diary_${idx + 1}",
                subjectHi = if (isNote && idx % 14 == 6) "सामान्य टिप्पणी" else subjHi,
                subjectEn = if (isNote && idx % 14 == 6) "General Note" else subjEn,
                titleHi = titlePair.titleHi,
                titleEn = titlePair.titleEn,
                descriptionHi = titlePair.descHi,
                descriptionEn = titlePair.descEn,
                assignedDate = isoOffset(assignedOffset),
                dueDate = isoOffset(dueOffset),
                kind = if (isNote) DiaryKind.NOTE else DiaryKind.HOMEWORK,
                hasAttachment = idx == 1 || idx == 4,
            )
        }
        return entries
    }

    private data class QuadInfo(
        val titleHi: String,
        val titleEn: String,
        val descHi: String,
        val descEn: String,
    )
}
