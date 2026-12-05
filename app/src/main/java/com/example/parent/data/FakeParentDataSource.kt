package com.example.parent.data

import com.example.parent.model.AttendanceDay
import com.example.parent.model.AttendanceStatus
import com.example.parent.model.AttendanceSummary
import com.example.parent.model.ChildProfile
import com.example.parent.model.ChildSummary
import com.example.parent.model.DemoDataMode
import com.example.parent.model.DiaryEntry
import com.example.parent.model.ExamResult
import com.example.parent.model.FeeReceipt
import com.example.parent.model.FeesSummary
import com.example.parent.model.NoticeItem
import com.example.parent.model.SubjectMark
import com.example.parent.model.UpcomingEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Universal demo data source for offline-free preview and testing.
 * Contains no real school names — strictly generic demo labels.
 */
class FakeParentDataSource : ParentDataSource {

    override val isFirestoreBacked: Boolean = false

    private val observedState = MutableStateFlow<ParentChildrenLoadState>(ParentChildrenLoadState.Loading)

    var debugDataMode: DemoDataMode = DemoDataMode.NORMAL
        set(value) {
            field = value
            refreshObservedState()
        }

    override fun observeChildren(guardianUid: String): Flow<ParentChildrenLoadState> {
        refreshObservedState()
        return observedState.asStateFlow()
    }

    override fun setDataScreenActive(active: Boolean) {
        // Local demo source does not attach network listeners.
    }

    override fun retry(guardianUid: String) {
        refreshObservedState()
    }

    private fun refreshObservedState() {
        observedState.value = when (debugDataMode) {
            DemoDataMode.LOADING -> ParentChildrenLoadState.Loading
            DemoDataMode.EMPTY -> ParentChildrenLoadState.Success(children = emptyList())
            DemoDataMode.ERROR -> ParentChildrenLoadState.Error(DataErrorKind.GENERIC)
            DemoDataMode.NORMAL -> ParentChildrenLoadState.Success(children = buildDemoChildren())
        }
    }

    private fun checkSimulatedError() {
        if (debugDataMode == DemoDataMode.ERROR) {
            throw IllegalStateException("Simulated demo data error")
        }
    }

    private val demoChildren = listOf(
        ChildProfile(
            id = "child_1",
            nameHi = "आरव शर्मा",
            nameEn = "Aarav Sharma",
            className = "6",
            section = "A",
            rollNumber = "14",
            schoolLabelHi = "डेमो विद्यालय (नमूना)",
            schoolLabelEn = "Demo School (Sample)",
            isDemo = true,
        ),
        ChildProfile(
            id = "child_2",
            nameHi = "अनन्या शर्मा",
            nameEn = "Ananya Sharma",
            className = "3",
            section = "B",
            rollNumber = "08",
            schoolLabelHi = "डेमो विद्यालय (नमूना)",
            schoolLabelEn = "Demo School (Sample)",
            isDemo = true,
        ),
    )

    override suspend fun children(): List<ChildSummary> {
        checkSimulatedError()
        if (debugDataMode == DemoDataMode.EMPTY) return emptyList()
        return buildDemoChildren()
    }

    private fun buildDemoChildren(): List<ChildSummary> {
        return demoChildren.map { child ->
            val dec = buildAttendanceSync(child.id, "2026-12")
            val nov = buildAttendanceSync(child.id, "2026-11")
            val oct = buildAttendanceSync(child.id, "2026-10")
            ChildSummary(
                child = child,
                attendanceSummary = dec,
                feesSummary = buildFeesSync(child.id),
                latestNotices = buildNoticesSync(child.id),
                results = buildResultsSync(child.id),
                upcomingEvent = if (child.id == "child_1") {
                    UpcomingEvent(
                        titleHi = "अर्धवार्षिक अभिभावक-शिक्षक बैठक (PTM)",
                        titleEn = "Half-Yearly Parent-Teacher Meeting (PTM)",
                        dateLabel = "14 Dec 2026",
                        subtitleHi = "सुबह 09:30 से 12:30 बजे • कक्षा 6-A",
                        subtitleEn = "09:30 AM – 12:30 PM • Class 6-A",
                    )
                } else {
                    UpcomingEvent(
                        titleHi = "गणित इकाई परीक्षा (Unit Test)",
                        titleEn = "Mathematics Unit Test",
                        dateLabel = "18 Dec 2026",
                        subtitleHi = "सुबह 09:00 बजे • अध्याय 4 से 7",
                        subtitleEn = "09:00 AM • Chapters 4 to 7",
                    )
                },
                monthlyAttendance = mapOf("2026-10" to oct, "2026-11" to nov, "2026-12" to dec),
                diaryEntries = buildDiarySync(child.id),
            )
        }
    }

    override suspend fun attendance(childId: String, month: String): AttendanceSummary {
        checkSimulatedError()
        val (labelHi, labelEn, _, offset) = when (month) {
            "2026-10" -> Quad("अक्टूबर 2026", "October 2026", 31, 3)
            "2026-11" -> Quad("नवंबर 2026", "November 2026", 30, 6)
            else -> Quad("दिसंबर 2026", "December 2026", 31, 1)
        }
        if (debugDataMode == DemoDataMode.EMPTY) {
            return AttendanceSummary(
                childId = childId,
                monthKey = month,
                monthLabelHi = labelHi,
                monthLabelEn = labelEn,
                todayStatus = AttendanceStatus.HOLIDAY,
                presentCount = 0,
                absentCount = 0,
                leaveCount = 0,
                holidayCount = 0,
                percentage = 0,
                firstDayOffset = offset,
                days = emptyList(),
            )
        }
        return buildAttendanceSync(childId, month)
    }

    private fun buildAttendanceSync(childId: String, month: String): AttendanceSummary {
        val isSecondChild = childId == "child_2"
        val (labelHi, labelEn, totalDays, offset) = when (month) {
            "2026-10" -> Quad("अक्टूबर 2026", "October 2026", 31, 3)
            "2026-11" -> Quad("नवंबर 2026", "November 2026", 30, 6)
            else -> Quad("दिसंबर 2026", "December 2026", 31, 1)
        }

        val days = (1..totalDays).map { day ->
            val weekday = (day - 1 + offset) % 7 // 0=Mon..6=Sun
            val status = when {
                weekday == 6 -> AttendanceStatus.HOLIDAY
                day == 25 && month == "2026-12" -> AttendanceStatus.HOLIDAY
                !isSecondChild && (day == 9 || day == 21) -> AttendanceStatus.ABSENT
                !isSecondChild && day == 15 -> AttendanceStatus.LEAVE
                isSecondChild && day == 7 -> AttendanceStatus.LEAVE
                isSecondChild && day == 19 -> AttendanceStatus.ABSENT
                else -> AttendanceStatus.PRESENT
            }
            AttendanceDay(dayOfMonth = day, status = status)
        }

        val present = days.count { it.status == AttendanceStatus.PRESENT }
        val absent = days.count { it.status == AttendanceStatus.ABSENT }
        val leave = days.count { it.status == AttendanceStatus.LEAVE }
        val holiday = days.count { it.status == AttendanceStatus.HOLIDAY }
        val working = (present + absent + leave).coerceAtLeast(1)
        val pct = ((present * 100.0) / working).toInt()

        return AttendanceSummary(
            childId = childId,
            monthKey = month,
            monthLabelHi = labelHi,
            monthLabelEn = labelEn,
            todayStatus = if (isSecondChild) AttendanceStatus.PRESENT else AttendanceStatus.PRESENT,
            presentCount = present,
            absentCount = absent,
            leaveCount = leave,
            holidayCount = holiday,
            percentage = pct,
            firstDayOffset = offset,
            days = days,
        )
    }

    override suspend fun fees(childId: String): FeesSummary {
        checkSimulatedError()
        if (debugDataMode == DemoDataMode.EMPTY) {
            return FeesSummary(
                childId = childId,
                pendingAmountInr = 0,
                paidTotalInr = 0,
                dueDateLabel = "—",
                receipts = emptyList(),
            )
        }
        return buildFeesSync(childId)
    }

    private fun buildFeesSync(childId: String): FeesSummary {
        return if (childId == "child_1") {
            FeesSummary(
                childId = childId,
                pendingAmountInr = 2850,
                paidTotalInr = 14200,
                dueDateLabel = "15 Dec 2026",
                receipts = listOf(
                    FeeReceipt(
                        receiptId = "DEMO-2026-410",
                        titleHi = "त्रैमासिक ट्यूशन फ़ीस (Q3)",
                        titleEn = "Quarterly Tuition Fee (Q3)",
                        amountInr = 4800,
                        dateLabel = "05 Oct 2026",
                        paymentModeHi = "स्कूल कार्यालय (नकद / रसीद)",
                        paymentModeEn = "School Counter (Cash / Receipt)",
                        isPaid = true,
                    ),
                    FeeReceipt(
                        receiptId = "DEMO-2026-308",
                        titleHi = "वार्षिक गतिविधि एवं परीक्षा शुल्क",
                        titleEn = "Annual Activity & Exam Fee",
                        amountInr = 4600,
                        dateLabel = "10 Jul 2026",
                        paymentModeHi = "स्कूल कार्यालय (UPI)",
                        paymentModeEn = "School Counter (UPI)",
                        isPaid = true,
                    ),
                    FeeReceipt(
                        receiptId = "DEMO-2026-119",
                        titleHi = "प्रथम सत्र शुल्क (Q1)",
                        titleEn = "First Term Fee (Q1)",
                        amountInr = 4800,
                        dateLabel = "12 Apr 2026",
                        paymentModeHi = "स्कूल कार्यालय (नकद)",
                        paymentModeEn = "School Counter (Cash)",
                        isPaid = true,
                    ),
                ),
            )
        } else {
            FeesSummary(
                childId = childId,
                pendingAmountInr = 0,
                paidTotalInr = 11400,
                dueDateLabel = "—",
                receipts = listOf(
                    FeeReceipt(
                        receiptId = "DEMO-2026-422",
                        titleHi = "त्रैमासिक ट्यूशन फ़ीस (Q3)",
                        titleEn = "Quarterly Tuition Fee (Q3)",
                        amountInr = 3800,
                        dateLabel = "07 Oct 2026",
                        paymentModeHi = "स्कूल कार्यालय (UPI)",
                        paymentModeEn = "School Counter (UPI)",
                        isPaid = true,
                    ),
                    FeeReceipt(
                        receiptId = "DEMO-2026-291",
                        titleHi = "द्वितीय सत्र शुल्क (Q2)",
                        titleEn = "Second Term Fee (Q2)",
                        amountInr = 3800,
                        dateLabel = "09 Jul 2026",
                        paymentModeHi = "स्कूल कार्यालय (नकद)",
                        paymentModeEn = "School Counter (Cash)",
                        isPaid = true,
                    ),
                    FeeReceipt(
                        receiptId = "DEMO-2026-104",
                        titleHi = "प्रथम सत्र शुल्क (Q1)",
                        titleEn = "First Term Fee (Q1)",
                        amountInr = 3800,
                        dateLabel = "11 Apr 2026",
                        paymentModeHi = "स्कूल कार्यालय (नकद)",
                        paymentModeEn = "School Counter (Cash)",
                        isPaid = true,
                    ),
                ),
            )
        }
    }

    override suspend fun results(childId: String): List<ExamResult> {
        checkSimulatedError()
        if (debugDataMode == DemoDataMode.EMPTY) return emptyList()
        return buildResultsSync(childId)
    }

    private fun buildResultsSync(childId: String): List<ExamResult> {
        return if (childId == "child_1") {
            listOf(
                ExamResult(
                    resultId = "res_hy_1",
                    examNameHi = "अर्धवार्षिक परीक्षा 2026",
                    examNameEn = "Half-Yearly Exam 2026",
                    termLabel = "Term 1 • 2026–27",
                    grade = "A",
                    percentage = 86.4,
                    remarksHi = "गणित और विज्ञान में उत्कृष्ट प्रदर्शन। कक्षा सहभागिता सराहनीय है।",
                    remarksEn = "Excellent performance in Maths and Science. Active classroom participation.",
                    subjects = listOf(
                        SubjectMark("हिंदी", "Hindi", 84, 100),
                        SubjectMark("अंग्रेज़ी", "English", 82, 100),
                        SubjectMark("गणित", "Mathematics", 92, 100),
                        SubjectMark("विज्ञान", "Science", 89, 100),
                        SubjectMark("सामाजिक विज्ञान", "Social Science", 85, 100),
                    ),
                ),
                ExamResult(
                    resultId = "res_ut_1",
                    examNameHi = "प्रथम इकाई परीक्षा (Unit Test 1)",
                    examNameEn = "Unit Test 1",
                    termLabel = "August 2026",
                    grade = "A+",
                    percentage = 90.0,
                    remarksHi = "निरंतर अभ्यास से बहुत अच्छा परिणाम आया है।",
                    remarksEn = "Consistent practice yielded a strong score across subjects.",
                    subjects = listOf(
                        SubjectMark("हिंदी", "Hindi", 22, 25),
                        SubjectMark("अंग्रेज़ी", "English", 23, 25),
                        SubjectMark("गणित", "Mathematics", 24, 25),
                        SubjectMark("विज्ञान", "Science", 21, 25),
                    ),
                ),
            )
        } else {
            listOf(
                ExamResult(
                    resultId = "res_hy_2",
                    examNameHi = "अर्धवार्षिक परीक्षा 2026",
                    examNameEn = "Half-Yearly Exam 2026",
                    termLabel = "Term 1 • 2026–27",
                    grade = "A+",
                    percentage = 91.5,
                    remarksHi = "पठन और लेखन कौशल में बहुत अच्छा सुधार।",
                    remarksEn = "Great progress in reading and writing skills.",
                    subjects = listOf(
                        SubjectMark("हिंदी", "Hindi", 92, 100),
                        SubjectMark("अंग्रेज़ी", "English", 90, 100),
                        SubjectMark("गणित", "Mathematics", 94, 100),
                        SubjectMark("पर्यावरण अध्ययन", "EVS", 90, 100),
                    ),
                ),
            )
        }
    }

    override suspend fun notices(childId: String): List<NoticeItem> {
        checkSimulatedError()
        if (debugDataMode == DemoDataMode.EMPTY) return emptyList()
        return buildNoticesSync(childId)
    }

    private fun buildNoticesSync(childId: String): List<NoticeItem> {
        val classLabel = if (childId == "child_2") "3-B" else "6-A"
        return listOf(
            NoticeItem(
                id = "notice_1_$childId",
                titleHi = "अभिभावक-शिक्षक बैठक (PTM) सूचना",
                titleEn = "Parent-Teacher Meeting (PTM) Notice",
                bodyHi = "सभी अभिभावकों को सूचित किया जाता है कि कक्षा $classLabel की अर्धवार्षिक प्रगति समीक्षा हेतु 14 दिसंबर को सुबह 09:30 से 12:30 बजे तक बैठक आयोजित की गई है। कृपया समय पर पधारें।",
                bodyEn = "Parents of Class $classLabel are invited for the Half-Yearly progress review meeting on 14 Dec from 09:30 AM to 12:30 PM. Kindly attend on time.",
                dateLabel = "04 Dec 2026",
                isImportant = true,
                categoryHi = "बैठक",
                categoryEn = "Meeting",
            ),
            NoticeItem(
                id = "notice_2_$childId",
                titleHi = "शीतकालीन समय-सारणी लागू",
                titleEn = "Winter School Timings Effective",
                bodyHi = "आगामी सोमवार से प्रातःकालीन प्रार्थना सभा का समय सुबह 08:30 बजे रहेगा तथा छुट्टी दोपहर 02:00 बजे होगी। कृपया बच्चों को गर्म स्वेटर अवश्य पहनाएँ।",
                bodyEn = "Starting next Monday, morning assembly begins at 08:30 AM and dismissal will be at 02:00 PM. Please ensure students wear warm winter sweaters.",
                dateLabel = "01 Dec 2026",
                isImportant = false,
                categoryHi = "समय-सारणी",
                categoryEn = "Timings",
            ),
            NoticeItem(
                id = "notice_3_$childId",
                titleHi = "विज्ञान प्रदर्शनी पंजीकरण",
                titleEn = "Science Exhibition Registration",
                bodyHi = "विद्यालय में होने वाली वार्षिक विज्ञान प्रदर्शनी में भाग लेने के इच्छुक विद्यार्थी अपने कक्षा शिक्षक के पास शुक्रवार तक नाम दर्ज करा सकते हैं।",
                bodyEn = "Students interested in participating in the annual science exhibition can register their names with their class teacher by Friday.",
                dateLabel = "27 Nov 2026",
                isImportant = false,
                categoryHi = "गतिविधि",
                categoryEn = "Activity",
            ),
        )
    }

    override suspend fun diary(childId: String): List<DiaryEntry> {
        checkSimulatedError()
        if (debugDataMode == DemoDataMode.EMPTY) return emptyList()
        return buildDiarySync(childId)
    }

    private fun buildDiarySync(childId: String): List<DiaryEntry> {
        return if (childId == "child_1") {
            listOf(
                DiaryEntry(
                    id = "diary_1",
                    subjectHi = "गणित",
                    subjectEn = "Mathematics",
                    titleHi = "अभ्यास 7.2 के प्रश्न 1 से 6",
                    titleEn = "Exercise 7.2 Questions 1 to 6",
                    descriptionHi = "भिन्न और दशमलव अध्याय से प्रश्न 1 से 6 तक कॉपी में हल करके लाएँ। सभी चरण साफ़-साफ़ लिखें।",
                    descriptionEn = "Solve questions 1 to 6 from the Fractions & Decimals chapter in your notebook with clear steps.",
                    assignedDate = "05 Dec 2026",
                    dueDate = "07 Dec 2026",
                ),
                DiaryEntry(
                    id = "diary_2",
                    subjectHi = "विज्ञान",
                    subjectEn = "Science",
                    titleHi = "पौधों के भागों का चित्र बनाएँ",
                    titleEn = "Draw Diagram of Plant Parts",
                    descriptionHi = "प्रैक्टिकल कॉपी में पौधे के मुख्य भागों का नामांकित चित्र बनाकर रंग भरें और दो कार्य लिखें।",
                    descriptionEn = "Draw and label a neat diagram of plant parts in your practical notebook and write two functions.",
                    assignedDate = "04 Dec 2026",
                    dueDate = "08 Dec 2026",
                ),
                DiaryEntry(
                    id = "diary_3",
                    subjectHi = "हिंदी",
                    subjectEn = "Hindi",
                    titleHi = "पाठ 8 का सुलेख एवं प्रश्नोत्तर",
                    titleEn = "Chapter 8 Handwriting & Q&A",
                    descriptionHi = "एक पृष्ठ सुंदर सुलेख लिखें तथा पाठ 8 के कठिन शब्दों के अर्थ याद करके आएँ।",
                    descriptionEn = "Write one page of neat Hindi handwriting and revise word meanings from Chapter 8.",
                    assignedDate = "03 Dec 2026",
                    dueDate = "06 Dec 2026",
                ),
            )
        } else {
            listOf(
                DiaryEntry(
                    id = "diary_2_1",
                    subjectHi = "अंग्रेज़ी",
                    subjectEn = "English",
                    titleHi = "कहानी पठन एवं 5 नए शब्द",
                    titleEn = "Story Reading & 5 New Words",
                    descriptionHi = "रीडर पुस्तक से पाठ 5 पढ़ें और 5 नए शब्दों का वाक्य में प्रयोग लिखें।",
                    descriptionEn = "Read Lesson 5 from the reader book and make sentences with 5 new words.",
                    assignedDate = "05 Dec 2026",
                    dueDate = "07 Dec 2026",
                ),
                DiaryEntry(
                    id = "diary_2_2",
                    subjectHi = "गणित",
                    subjectEn = "Mathematics",
                    titleHi = "12 और 13 का पहाड़ा याद करें",
                    titleEn = "Revise Tables of 12 & 13",
                    descriptionHi = "12 व 13 का पहाड़ा कॉपी में दो बार लिखें और मौखिक अभ्यास करें।",
                    descriptionEn = "Write multiplication tables of 12 and 13 twice in your notebook and practice orally.",
                    assignedDate = "04 Dec 2026",
                    dueDate = "06 Dec 2026",
                ),
            )
        }
    }

    private data class Quad(
        val labelHi: String,
        val labelEn: String,
        val totalDays: Int,
        val offset: Int,
    )
}
