package com.example.parent.data

import com.example.parent.model.AttendanceSummary
import com.example.parent.model.ChildSummary
import com.example.parent.model.DiaryEntry
import com.example.parent.model.ExamResult
import com.example.parent.model.FeesSummary
import com.example.parent.model.NoticeItem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest

/**
 * Runtime-switchable [ParentDataSource] allowing Remote Config flags and debug-only source
 * overrides to toggle cleanly between [FakeParentDataSource] and [FirestoreParentDataSource]
 * without tearing down collectors or leaking listeners.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SwitchableParentDataSource(
    val fakeDataSource: FakeParentDataSource = FakeParentDataSource(),
    val firestoreDataSource: FirestoreParentDataSource = FirestoreParentDataSource(),
    initialUseFirestore: Boolean = false,
) : ParentDataSource {

    private val useFirestoreState = MutableStateFlow(initialUseFirestore)

    @Volatile
    private var screenActive: Boolean = false

    override val isFirestoreBacked: Boolean
        get() = useFirestoreState.value

    private fun activeSource(): ParentDataSource {
        return if (useFirestoreState.value) firestoreDataSource else fakeDataSource
    }

    fun setUseFirestore(useFirestore: Boolean) {
        if (useFirestoreState.value == useFirestore) return
        if (!useFirestore) {
            firestoreDataSource.setDataScreenActive(false)
            firestoreDataSource.clearSession()
        }
        useFirestoreState.value = useFirestore
        activeSource().setDataScreenActive(screenActive)
    }

    override fun observeChildren(guardianUid: String): Flow<ParentChildrenLoadState> {
        return useFirestoreState.flatMapLatest { live ->
            val target = if (live) firestoreDataSource else fakeDataSource
            target.observeChildren(guardianUid)
        }
    }

    override fun setDataScreenActive(active: Boolean) {
        screenActive = active
        activeSource().setDataScreenActive(active)
    }

    override fun retry(guardianUid: String) {
        activeSource().retry(guardianUid)
    }

    override suspend fun refreshNow(guardianUid: String): Boolean {
        return activeSource().refreshNow(guardianUid)
    }

    override fun setSelectedChildPath(documentPath: String?) {
        firestoreDataSource.setSelectedChildPath(documentPath)
    }

    override fun clearSession() {
        firestoreDataSource.clearSession()
    }

    fun close() {
        firestoreDataSource.close()
    }

    override suspend fun children(): List<ChildSummary> = activeSource().children()

    override suspend fun attendance(childId: String, month: String): AttendanceSummary =
        activeSource().attendance(childId, month)

    override suspend fun fees(childId: String): FeesSummary = activeSource().fees(childId)

    override suspend fun results(childId: String): List<ExamResult> = activeSource().results(childId)

    override suspend fun notices(childId: String): List<NoticeItem> = activeSource().notices(childId)

    override suspend fun diary(childId: String): List<DiaryEntry> = activeSource().diary(childId)
}
