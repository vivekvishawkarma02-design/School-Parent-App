package com.example.parent.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.parent.R
import com.example.parent.data.NoticeUnreadStore
import com.example.parent.data.PreferencesRepository
import com.example.parent.model.ChildEnrollmentStatus
import com.example.parent.model.ChildSummary
import com.example.parent.model.DiaryEntry
import com.example.parent.ui.feedback.FeedbackController
import com.example.parent.ui.screens.SchoolCalendarScreen
import com.example.parent.ui.screens.TimetableScreen
import com.example.parent.ui.state.ParentUiState
import com.example.parent.ui.state.ScreenDataState
import kotlinx.coroutines.launch
import com.example.parent.model.i18n.parentUiStr

internal data class HomeworkLocalState(
    val doneEntryIds: Set<String>,
    val unreadDiaryIds: Set<String>,
    val onToggleDone: (DiaryEntry, Boolean) -> Unit,
)

@Composable
internal fun rememberHomeworkLocalState(
    activeUid: String?,
    activeChildId: String,
    diaryEntries: List<DiaryEntry>,
    unreadStore: NoticeUnreadStore,
    unreadRevision: Int,
    feedbackController: FeedbackController,
): HomeworkLocalState {
    val context = LocalContext.current
    val prefsRepo = remember(context.applicationContext) {
        PreferencesRepository(context.applicationContext)
    }
    val doneTokens by prefsRepo.completedHomeworkTokensFlow.collectAsStateWithLifecycle(emptySet())
    val doneIds = remember(doneTokens, activeChildId) {
        PreferencesRepository.extractEntryIdsForChild(doneTokens, activeChildId)
    }
    val readDiaryIds = remember(unreadRevision, activeUid, activeChildId) {
        if (activeChildId.isBlank()) emptySet() else unreadStore.readDiaryIds(activeUid, activeChildId)
    }
    val unreadDiaryIds = remember(readDiaryIds, diaryEntries, activeChildId) {
        if (activeChildId.isBlank()) {
            emptySet()
        } else {
            diaryEntries.mapNotNull { it.id.takeIf { id -> id.isNotBlank() && id !in readDiaryIds } }.toSet()
        }
    }
    val scope = rememberCoroutineScope()
    val onToggle: (DiaryEntry, Boolean) -> Unit = { entry, done ->
        if (activeChildId.isNotBlank()) {
            scope.launch { prefsRepo.setHomeworkDone(activeChildId, entry.id, done) }
            if (done) {
                feedbackController.showSuccess(
                    message = context.getString(R.string.homework_marked_done_banner),
                    actionLabel = context.getString(R.string.homework_undo_action),
                    onAction = { scope.launch { prefsRepo.setHomeworkDone(activeChildId, entry.id, false) } },
                )
            } else {
                feedbackController.showInfo(context.getString(R.string.homework_marked_undone_banner))
            }
        }
    }
    return HomeworkLocalState(
        doneEntryIds = doneIds,
        unreadDiaryIds = unreadDiaryIds,
        onToggleDone = onToggle,
    )
}

@Composable
internal fun TimetableSubScreenContent(
    uiState: ParentUiState,
    isHindi: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    nowMsProvider: () -> Long,
    modifier: Modifier = Modifier,
) {
    val selectedChild = uiState.selectedChild
    val timetable = selectedChild?.timetable
    val timetableState = mapChildFieldState(uiState.childrenState, timetable, timetable?.hasAnyPeriods == true)
    val classLabel = listOfNotNull(
        selectedChild?.child?.className?.trim()?.takeIf { it.isNotEmpty() },
        selectedChild?.child?.section?.trim()?.takeIf { it.isNotEmpty() },
    ).joinToString("-")

    TimetableScreen(
        timetable = timetable,
        classLabel = classLabel,
        isHindi = isHindi,
        onBack = onBack,
        timetableState = timetableState,
        childStatus = selectedChild?.child?.status ?: ChildEnrollmentStatus.ACTIVE,
        readOnlyUntilMs = selectedChild?.child?.readOnlyUntilMs,
        leftDateLabel = selectedChild?.child?.leftDateLabel.orEmpty(),
        summaryUpdatedAtMs = selectedChild?.child?.updatedAtMs ?: 0L,
        isRefreshing = uiState.isRefreshing,
        onRefresh = onRefresh,
        onRetry = onRetry,
        isDemoSession = uiState.isDemoSession,
        requiresAppUpdate = uiState.requiresAppUpdate,
        dataErrorKind = uiState.dataErrorKind,
        nowMsProvider = nowMsProvider,
        isOffline = !uiState.isOnline,
        childName = selectedChild?.child?.displayName(isHindi).orEmpty(),
        schoolName = selectedChild?.let {
            parentUiStr(isHindi, it.child.schoolLabelHi, it.child.schoolLabelEn)
        }.orEmpty(),
        modifier = modifier,
    )
}

@Composable
internal fun CalendarSubScreenContent(
    uiState: ParentUiState,
    isHindi: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    nowMsProvider: () -> Long,
    onFeedbackMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedChild = uiState.selectedChild
    val calendar = selectedChild?.calendar.orEmpty()
    val calendarState = mapChildFieldState(uiState.childrenState, calendar, calendar.isNotEmpty())

    SchoolCalendarScreen(
        calendarItems = calendar,
        isHindi = isHindi,
        onBack = onBack,
        calendarState = calendarState,
        childStatus = selectedChild?.child?.status ?: ChildEnrollmentStatus.ACTIVE,
        readOnlyUntilMs = selectedChild?.child?.readOnlyUntilMs,
        leftDateLabel = selectedChild?.child?.leftDateLabel.orEmpty(),
        isRefreshing = uiState.isRefreshing,
        onRefresh = onRefresh,
        onRetry = onRetry,
        isDemoSession = uiState.isDemoSession,
        requiresAppUpdate = uiState.requiresAppUpdate,
        dataErrorKind = uiState.dataErrorKind,
        nowMsProvider = nowMsProvider,
        onFeedbackMessage = onFeedbackMessage,
        isOffline = !uiState.isOnline,
        childName = selectedChild?.child?.displayName(isHindi).orEmpty(),
        schoolName = selectedChild?.let {
            parentUiStr(isHindi, it.child.schoolLabelHi, it.child.schoolLabelEn)
        }.orEmpty(),
        modifier = modifier,
    )
}

internal fun <T> mapChildFieldState(
    childrenState: ScreenDataState<List<ChildSummary>>,
    data: T?,
    hasContent: Boolean,
): ScreenDataState<T> = when (childrenState) {
    ScreenDataState.Loading -> ScreenDataState.Loading
    ScreenDataState.Error -> ScreenDataState.Error
    ScreenDataState.Empty -> ScreenDataState.Empty
    is ScreenDataState.Content -> if (data != null && hasContent) ScreenDataState.Content(data) else ScreenDataState.Empty
}
