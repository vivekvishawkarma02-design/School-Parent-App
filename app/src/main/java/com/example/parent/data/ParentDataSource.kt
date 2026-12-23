package com.example.parent.data

import com.example.parent.model.AttendanceSummary
import com.example.parent.model.ChildSummary
import com.example.parent.model.DiaryEntry
import com.example.parent.model.ExamResult
import com.example.parent.model.FeesSummary
import com.example.parent.model.NoticeItem
import kotlinx.coroutines.flow.Flow

enum class DataErrorKind {
    PERMISSION_DENIED,
    MISSING_INDEX,
    TIMEOUT_OR_OFFLINE,
    NOT_CONFIGURED,
    GENERIC,
}

sealed interface ParentChildrenLoadState {
    data object Loading : ParentChildrenLoadState
    data class Success(
        val children: List<ChildSummary>,
        val requiresAppUpdate: Boolean = false,
        val isFromCache: Boolean = false,
        val removedChildCount: Int = 0,
    ) : ParentChildrenLoadState
    data class Error(val kind: DataErrorKind) : ParentChildrenLoadState
}

/**
 * Abstraction for parent-facing school data.
 * Implementations switch between local demo data and live Firestore without altering UI.
 */
interface ParentDataSource {
    val isFirestoreBacked: Boolean

    fun observeChildren(guardianUid: String): Flow<ParentChildrenLoadState>
    fun setDataScreenActive(active: Boolean)
    fun retry(guardianUid: String)
    suspend fun refreshNow(guardianUid: String): Boolean {
        retry(guardianUid)
        return true
    }

    fun setSelectedChildPath(documentPath: String?) {}
    fun clearSession() {}

    suspend fun children(): List<ChildSummary>
    suspend fun attendance(childId: String, month: String): AttendanceSummary
    suspend fun fees(childId: String): FeesSummary
    suspend fun results(childId: String): List<ExamResult>
    suspend fun notices(childId: String): List<NoticeItem>
    suspend fun diary(childId: String): List<DiaryEntry>
}
