package com.example.parent.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.parent.R
import com.example.parent.data.DataErrorKind
import com.example.parent.data.LearningScheduleHelpers
import com.example.parent.data.ParentSuiteLocalPrefs
import com.example.parent.model.ChildSummary
import com.example.parent.model.DiaryEntry
import com.example.parent.model.ExamResult
import com.example.parent.model.ParentInstitutionMode
import com.example.parent.model.ParentInstitutionModeResolver
import com.example.parent.ui.design.ActionCard
import com.example.parent.ui.design.DesignDataErrorState
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.DesignUpdateRequiredCard
import com.example.parent.ui.design.EmptyState
import com.example.parent.ui.design.OfflineBanner
import com.example.parent.ui.design.ScreenScaffold
import com.example.parent.ui.design.SkeletonCard
import com.example.parent.ui.state.ScreenDataState
import com.example.parent.ui.theme.AppTopHeader
import com.example.parent.ui.theme.LocalReduceMotion
import com.example.parent.ui.theme.ParentDisplayFormatters
import com.example.parent.ui.theme.StatusTone
import java.util.Locale

/**
 * Learning hub ("पढ़ाई" / "Learning") gathering Homework, Syllabus, Timetable,
 * School Calendar, Results, and Library under one calm bottom tab.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LearningHubScreen(
    selectedChild: ChildSummary?,
    childrenState: ScreenDataState<List<ChildSummary>>,
    diaryEntries: List<DiaryEntry>,
    results: List<ExamResult>,
    doneHomeworkIds: Set<String>,
    isHindi: Boolean,
    isOnline: Boolean,
    isFromCache: Boolean,
    isRefreshing: Boolean,
    isDemoSession: Boolean,
    requiresAppUpdate: Boolean,
    dataErrorKind: DataErrorKind,
    nowMsProvider: () -> Long,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onOpenHomework: () -> Unit,
    onOpenCurriculum: () -> Unit,
    onOpenTimetable: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenResults: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenAddChild: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    isChildUnlinked: Boolean = false,
) {
    val reduceMotion = LocalReduceMotion.current

    ScreenScaffold(
        modifier = modifier,
        extraBottomGap = DesignTokens.Spacing.md,
    ) { scrollBottomPadding ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .testTag("learning_hub_pull_refresh"),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("learning_hub_list"),
                contentPadding = PaddingValues(
                    start = DesignTokens.Spacing.screenMargin,
                    end = DesignTokens.Spacing.screenMargin,
                    top = DesignTokens.Spacing.sm,
                    bottom = scrollBottomPadding,
                ),
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm),
            ) {
                item(key = "learning_header") {
                    val context = androidx.compose.ui.platform.LocalContext.current
                    val modeOverride by ParentSuiteLocalPrefs.rememberInstitutionModeOverride(context)
                    val instMode = remember(modeOverride, selectedChild) {
                        ParentInstitutionModeResolver.resolve(modeOverride, listOfNotNull(selectedChild))
                    }
                    val subtitleText = if (instMode == ParentInstitutionMode.SCHOOL) {
                        stringResource(R.string.learning_hub_subtitle)
                    } else {
                        "${instMode.homeworkHeading(isHindi)} · ${instMode.resultsHeading(isHindi)}"
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)) {
                        AppTopHeader(
                            title = stringResource(R.string.learning_hub_title),
                            subtitle = subtitleText,
                            titleStyle = MaterialTheme.typography.headlineSmall,
                            showDemoBadge = isDemoSession,
                            applySystemTopInsets = true,
                            headerTestTag = "learning_hub_header",
                            horizontalPadding = 0.dp,
                            topSpacingAfterInset = 0.dp,
                            bottomSpacing = 0.dp,
                        )
                        if ((!isOnline || isFromCache) && selectedChild != null) {
                            OfflineBanner(isOffline = !isOnline, onRetry = onRefresh)
                        }
                    }
                }

                item(key = "learning_body") {
                    if (requiresAppUpdate) {
                        DesignUpdateRequiredCard()
                        return@item
                    }
                    AnimatedContent(
                        targetState = childrenState,
                        transitionSpec = {
                            if (reduceMotion) fadeIn(snap()) togetherWith fadeOut(snap())
                            else fadeIn() togetherWith fadeOut()
                        },
                        label = "learning_hub_state_transition",
                    ) { state ->
                        when (state) {
                            ScreenDataState.Loading -> Column(
                                modifier = Modifier.testTag("learning_hub_loading"),
                                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm),
                            ) {
                                repeat(4) { SkeletonCard() }
                            }

                            ScreenDataState.Error -> if (isChildUnlinked && dataErrorKind == DataErrorKind.PERMISSION_DENIED) {
                                EmptyState(
                                    icon = Icons.Rounded.LinkOff,
                                    title = stringResource(R.string.child_unlinked_title),
                                    subtitle = stringResource(R.string.child_unlinked_subtitle),
                                    actionLabel = stringResource(R.string.child_unlinked_relink_button),
                                    onActionClick = onOpenAddChild ?: onRetry,
                                    actionTestTag = "child_unlinked_relink_button",
                                    testTag = "child_unlinked_state",
                                )
                            } else {
                                DesignDataErrorState(
                                    onRetry = onRetry,
                                    cardTestTag = "learning_hub_error",
                                    retryTestTag = "learning_hub_retry_button",
                                    errorKind = dataErrorKind,
                                    errorCode = dataErrorKind.name,
                                    onRelink = onOpenAddChild,
                                )
                            }

                            ScreenDataState.Empty -> if (isChildUnlinked) {
                                EmptyState(
                                    icon = Icons.Rounded.LinkOff,
                                    title = stringResource(R.string.child_unlinked_title),
                                    subtitle = stringResource(R.string.child_unlinked_subtitle),
                                    actionLabel = stringResource(R.string.child_unlinked_relink_button),
                                    onActionClick = onOpenAddChild ?: onRetry,
                                    actionTestTag = "child_unlinked_relink_button",
                                    testTag = "child_unlinked_state",
                                )
                            } else {
                                EmptyState(
                                    icon = Icons.Rounded.FamilyRestroom,
                                    title = stringResource(R.string.empty_children_title),
                                    subtitle = stringResource(R.string.empty_children_subtitle),
                                    actionLabel = if (onOpenAddChild != null) stringResource(R.string.add_child_button) else null,
                                    onActionClick = onOpenAddChild,
                                    actionTestTag = "learning_hub_add_child_button",
                                    testTag = "learning_hub_empty",
                                )
                            }

                            is ScreenDataState.Content -> {
                                val child = selectedChild ?: state.data.firstOrNull()
                                if (child == null) {
                                    EmptyState(
                                        icon = Icons.Rounded.FamilyRestroom,
                                        title = stringResource(R.string.empty_children_title),
                                        subtitle = stringResource(R.string.empty_children_subtitle),
                                        actionLabel = if (onOpenAddChild != null) stringResource(R.string.add_child_button) else null,
                                        onActionClick = onOpenAddChild,
                                        actionTestTag = "learning_hub_add_child_button",
                                        testTag = "learning_hub_empty",
                                    )
                                } else {
                                    LearningHubCards(
                                        child = child,
                                        diaryEntries = diaryEntries,
                                        results = results,
                                        doneHomeworkIds = doneHomeworkIds,
                                        instMode = instMode,
                                        isHindi = isHindi,
                                        nowMs = nowMsProvider(),
                                        onOpenHomework = onOpenHomework,
                                        onOpenCurriculum = onOpenCurriculum,
                                        onOpenTimetable = onOpenTimetable,
                                        onOpenCalendar = onOpenCalendar,
                                        onOpenResults = onOpenResults,
                                        onOpenLibrary = onOpenLibrary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LearningHubCards(
    child: ChildSummary,
    diaryEntries: List<DiaryEntry>,
    results: List<ExamResult>,
    doneHomeworkIds: Set<String>,
    instMode: ParentInstitutionMode,
    isHindi: Boolean,
    nowMs: Long,
    onOpenHomework: () -> Unit,
    onOpenCurriculum: () -> Unit,
    onOpenTimetable: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenResults: () -> Unit,
    onOpenLibrary: () -> Unit,
) {
    val hwCounts = remember(diaryEntries, doneHomeworkIds, nowMs) {
        LearningScheduleHelpers.computeHomeworkSummaryCounts(diaryEntries, doneHomeworkIds, nowMs)
    }
    val hwDueSoon = hwCounts.dueToday + hwCounts.dueTomorrow
    val hwSubtitle = if (diaryEntries.isEmpty()) {
        stringResource(R.string.home_no_diary)
    } else if (hwDueSoon > 0) {
        stringResource(R.string.learning_hw_due_badge, hwCounts.dueToday, hwCounts.dueTomorrow)
    } else {
        stringResource(R.string.learning_hw_none_due)
    }
    val hwBadge = when {
        hwCounts.overdue > 0 -> stringResource(R.string.learning_hw_overdue_badge, hwCounts.overdue)
        hwDueSoon > 0 -> stringResource(R.string.learning_hw_due_short, hwDueSoon)
        else -> null
    }
    val hwBadgeTone = when {
        hwCounts.overdue > 0 -> StatusTone.DANGER
        hwCounts.dueToday > 0 -> StatusTone.WARNING
        else -> StatusTone.INFO
    }

    val curriculum = child.curriculum
    val curriculumSubtitle = if (curriculum.isEmpty()) {
        stringResource(R.string.learning_not_published)
    } else {
        val avgPercent = computeOverallCurriculumPercent(curriculum)
        stringResource(R.string.learning_syllabus_subtitle, curriculum.size, avgPercent)
    }

    val timetable = child.timetable
    val timetableSubtitle = if (timetable == null || !timetable.hasAnyPeriods) {
        stringResource(R.string.learning_not_published)
    } else {
        val todayDay = LearningScheduleHelpers.istDayOfWeekMon1(nowMs)
        val count = timetable.days.firstOrNull { it.day == todayDay }?.periods?.size ?: 0
        if (count > 0) {
            stringResource(R.string.learning_timetable_subtitle, count)
        } else {
            stringResource(R.string.learning_timetable_none_today)
        }
    }

    val nextCalendar = remember(child.calendar, nowMs) {
        LearningScheduleHelpers.nextUpcomingCalendarItem(child.calendar, nowMs)
    }
    val calendarSubtitle = if (nextCalendar == null) {
        stringResource(R.string.learning_not_published)
    } else {
        val dateText = ParentDisplayFormatters.formatDate(nextCalendar.item.dateIso, isHindi = isHindi, compact = true)
        stringResource(R.string.learning_calendar_subtitle, nextCalendar.item.title, dateText)
    }

    val resultsSubtitle = if (results.isEmpty()) {
        stringResource(R.string.learning_not_published)
    } else {
        val latest = results.first()
        val pctText = if (latest.percentage % 1.0 == 0.0) {
            String.format(Locale.US, "%.0f%%", latest.percentage)
        } else {
            String.format(Locale.US, "%.1f%%", latest.percentage)
        }
        val latestSummary = listOf(pctText, latest.grade.trim()).filter { it.isNotEmpty() }.joinToString(" • ")
        stringResource(R.string.learning_results_subtitle, results.size, latestSummary)
    }

    val library = child.library
    val librarySubtitle = if (library == null || !library.hasDisplayableSummary) {
        stringResource(R.string.learning_not_published)
    } else {
        stringResource(R.string.learning_library_subtitle, library.openCount, library.overdueCount)
    }

    Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm)) {
        ActionCard(
            title = if (instMode == ParentInstitutionMode.SCHOOL) {
                stringResource(R.string.homework_screen_title)
            } else {
                instMode.homeworkHeading(isHindi)
            },
            subtitle = hwSubtitle,
            icon = Icons.AutoMirrored.Rounded.MenuBook,
            tone = StatusTone.INFO,
            prominent = true,
            badgeText = hwBadge,
            badgeTone = hwBadgeTone,
            onClick = onOpenHomework,
            testTag = "learning_card_homework",
        )
        ActionCard(
            title = stringResource(R.string.home_card_curriculum_title),
            subtitle = curriculumSubtitle,
            icon = Icons.Rounded.AutoStories,
            tone = StatusTone.INFO,
            onClick = onOpenCurriculum,
            testTag = "learning_card_curriculum",
        )
        ActionCard(
            title = stringResource(R.string.timetable_screen_title),
            subtitle = timetableSubtitle,
            icon = Icons.Rounded.Schedule,
            tone = StatusTone.INFO,
            onClick = onOpenTimetable,
            testTag = "learning_card_timetable",
        )
        ActionCard(
            title = stringResource(R.string.learning_calendar_title),
            subtitle = calendarSubtitle,
            icon = Icons.Rounded.CalendarMonth,
            tone = StatusTone.SUCCESS,
            onClick = onOpenCalendar,
            testTag = "learning_card_calendar",
        )
        ActionCard(
            title = if (instMode == ParentInstitutionMode.SCHOOL) {
                stringResource(R.string.results_title)
            } else {
                instMode.resultsHeading(isHindi)
            },
            subtitle = resultsSubtitle,
            icon = Icons.Rounded.School,
            tone = StatusTone.SUCCESS,
            onClick = onOpenResults,
            testTag = "learning_card_results",
        )
        ActionCard(
            title = stringResource(R.string.home_card_library_title),
            subtitle = librarySubtitle,
            icon = Icons.Rounded.LocalLibrary,
            tone = if ((library?.overdueCount ?: 0) > 0) StatusTone.WARNING else StatusTone.INFO,
            onClick = onOpenLibrary,
            testTag = "learning_card_library",
        )
        var showHandbookSheet by remember { mutableStateOf(false) }
        ActionCard(
            title = stringResource(R.string.learning_handbook_title),
            subtitle = stringResource(R.string.learning_handbook_subtitle),
            icon = Icons.Rounded.Info,
            tone = StatusTone.INFO,
            onClick = { showHandbookSheet = true },
            testTag = "learning_card_handbook",
        )
        if (showHandbookSheet) {
            ParentHandbookSheet(
                onDismiss = { showHandbookSheet = false },
            )
        }
        StudyFocusTimerAndFlashcardsCard(isHindi = isHindi)
    }
}
