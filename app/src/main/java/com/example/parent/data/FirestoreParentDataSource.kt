package com.example.parent.data

import com.example.parent.model.AttendanceSummary
import com.example.parent.model.ChildSummary
import com.example.parent.model.DiaryEntry
import com.example.parent.model.ExamResult
import com.example.parent.model.FeesSummary
import com.example.parent.model.NoticeItem

/**
 * Placeholder Firestore implementation of [ParentDataSource].
 * Intentionally performs no Firestore reads in the P0 shell until schema & collection paths
 * are finalized in the main School Report Card project.
 */
class FirestoreParentDataSource : ParentDataSource {

    override suspend fun children(): List<ChildSummary> {
        // TODO: Connect FirebaseFirestore queries once parent-child linking schema is finalized.
        return emptyList()
    }

    override suspend fun attendance(childId: String, month: String): AttendanceSummary {
        // TODO: Query monthly attendance summary for childId and month.
        throw NotImplementedError("FirestoreParentDataSource.attendance is not wired yet.")
    }

    override suspend fun fees(childId: String): FeesSummary {
        // TODO: Query fee dues and payment receipt records for childId.
        throw NotImplementedError("FirestoreParentDataSource.fees is not wired yet.")
    }

    override suspend fun results(childId: String): List<ExamResult> {
        // TODO: Query published exam results for childId.
        return emptyList()
    }

    override suspend fun notices(childId: String): List<NoticeItem> {
        // TODO: Query school and class notices relevant to childId.
        return emptyList()
    }

    override suspend fun diary(childId: String): List<DiaryEntry> {
        // TODO: Query daily homework diary entries for childId.
        return emptyList()
    }
}
