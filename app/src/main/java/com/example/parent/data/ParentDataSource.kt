package com.example.parent.data

import com.example.parent.model.AttendanceSummary
import com.example.parent.model.ChildSummary
import com.example.parent.model.DiaryEntry
import com.example.parent.model.ExamResult
import com.example.parent.model.FeesSummary
import com.example.parent.model.NoticeItem

/**
 * Abstraction for parent-facing school data.
 * Implementations can switch between local demo data and live Firestore without altering UI.
 */
interface ParentDataSource {
    suspend fun children(): List<ChildSummary>
    suspend fun attendance(childId: String, month: String): AttendanceSummary
    suspend fun fees(childId: String): FeesSummary
    suspend fun results(childId: String): List<ExamResult>
    suspend fun notices(childId: String): List<NoticeItem>
    suspend fun diary(childId: String): List<DiaryEntry>
}
