package com.example.parent.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.parent.R
import com.example.parent.data.DataErrorKind
import com.example.parent.data.HomeworkKindFilter
import com.example.parent.data.HomeworkSummaryFilter
import com.example.parent.data.LearningScheduleHelpers
import com.example.parent.data.ParentSuiteLocalPrefs
import com.example.parent.model.ChildSummary
import com.example.parent.model.DiaryEntry
import com.example.parent.model.ParentInstitutionMode
import com.example.parent.model.ParentInstitutionModeResolver
import com.example.parent.ui.theme.ParentDisplayFormatters
import com.example.parent.ui.design.DesignDataErrorState
import com.example.parent.ui.design.DesignLoadingSkeletonList
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.DesignUpdateRequiredCard
import com.example.parent.ui.design.EmptyState
import com.example.parent.ui.design.FormField
import com.example.parent.ui.design.OfflineBanner
import com.example.parent.ui.design.ScreenScaffold
import com.example.parent.ui.design.SecondaryButton
import com.example.parent.ui.state.ScreenDataState
import com.example.parent.ui.theme.AppTopHeader
import com.example.parent.ui.theme.StatusMessageBox
import com.example.parent.ui.theme.StatusTone
import com.example.parent.model.i18n.parentUiStr
import com.example.parent.util.ParentReportPdfGenerator
import com.example.parent.util.ParentSchedulePdfExports

enum class HomeworkFilter {
    ALL,
    HOMEWORK,
    NOTES,
    UNREAD,
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeworkScreen(
    diaryEntries: List<DiaryEntry>,
    isHindi: Boolean,
    onBack: () -> Unit,
    onOpenDiaryDetail: (DiaryEntry) -> Unit,
    modifier: Modifier = Modifier,
    diaryState: ScreenDataState<List<DiaryEntry>> =
        if (diaryEntries.isEmpty()) ScreenDataState.Empty else ScreenDataState.Content(diaryEntries),
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onRetry: () -> Unit = {},
    isDemoSession: Boolean = true,
    requiresAppUpdate: Boolean = false,
    dataErrorKind: DataErrorKind = DataErrorKind.GENERIC,
    initialFilter: HomeworkFilter = HomeworkFilter.ALL,
    selectedChild: ChildSummary? = null,
    nowMsProvider: () -> Long = System::currentTimeMillis,
    doneEntryIds: Set<String> = emptySet(),
    unreadDiaryIds: Set<String> = emptySet(),
    onToggleDone: (DiaryEntry, Boolean) -> Unit = { _, _ -> },
    isOffline: Boolean = false,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val shareChooserTitle = stringResource(R.string.detail_share_chooser)
    var activeFilter by rememberSaveable { mutableStateOf(initialFilter) }
    var activeSummaryFilter by rememberSaveable { mutableStateOf(HomeworkSummaryFilter.ALL) }
    var selectedSubject by rememberSaveable { mutableStateOf<String?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showOlder by rememberSaveable { mutableStateOf(false) }
    var showCompleted by rememberSaveable { mutableStateOf(true) }

    val nowMs = nowMsProvider()
    val labelOverdue = stringResource(R.string.homework_group_overdue)
    val labelToday = stringResource(R.string.homework_group_today)
    val labelTomorrow = stringResource(R.string.homework_group_tomorrow)
    val labelThisWeek = stringResource(R.string.homework_group_this_week)
    val labelLater = stringResource(R.string.homework_group_later)

    val sourceEntries = (diaryState as? ScreenDataState.Content)?.data ?: diaryEntries
    val effectiveEntries = remember(sourceEntries, activeFilter, unreadDiaryIds) {
        if (activeFilter == HomeworkFilter.UNREAD) {
            sourceEntries.filter { it.id in unreadDiaryIds }
        } else {
            sourceEntries
        }
    }
    val summaryCounts = remember(sourceEntries, doneEntryIds, nowMs) {
        LearningScheduleHelpers.computeHomeworkSummaryCounts(sourceEntries, doneEntryIds, nowMs)
    }
    val weeklyProgress = remember(sourceEntries, doneEntryIds, nowMs) {
        LearningScheduleHelpers.computeHomeworkWeeklyProgress(sourceEntries, doneEntryIds, nowMs)
    }
    val distinctSubjects = remember(sourceEntries, isHindi) {
        LearningScheduleHelpers.extractDistinctSubjects(sourceEntries, isHindi)
    }
    val kindFilter = when (activeFilter) {
        HomeworkFilter.ALL, HomeworkFilter.UNREAD -> HomeworkKindFilter.ALL
        HomeworkFilter.HOMEWORK -> HomeworkKindFilter.HOMEWORK
        HomeworkFilter.NOTES -> HomeworkKindFilter.NOTES
    }
    val grouped = remember(
        effectiveEntries,
        doneEntryIds,
        nowMs,
        isHindi,
        kindFilter,
        activeSummaryFilter,
        selectedSubject,
        searchQuery,
    ) {
        LearningScheduleHelpers.filterAndGroupHomework(
            entries = effectiveEntries,
            doneEntryIds = doneEntryIds,
            nowMs = nowMs,
            isHindi = isHindi,
            kindFilter = kindFilter,
            summaryFilter = activeSummaryFilter,
            selectedSubject = selectedSubject,
            searchQuery = searchQuery,
        )
    }

    ScreenScaffold(modifier = modifier) { scrollBottomPadding ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .testTag("homework_pull_refresh"),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("homework_list"),
                contentPadding = PaddingValues(
                    start = DesignTokens.Spacing.screenMargin,
                    end = DesignTokens.Spacing.screenMargin,
                    top = DesignTokens.Spacing.sm,
                    bottom = scrollBottomPadding,
                ),
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm),
            ) {
                item(key = "header") {
                    val modeOverride by ParentSuiteLocalPrefs.rememberInstitutionModeOverride(context)
                    val instMode = remember(modeOverride, selectedChild) {
                        ParentInstitutionModeResolver.resolve(modeOverride, listOfNotNull(selectedChild))
                    }
                    AppTopHeader(
                        title = stringResource(R.string.homework_screen_title),
                        subtitle = if (instMode != ParentInstitutionMode.SCHOOL) instMode.homeworkHeading(isHindi) else null,
                        titleStyle = MaterialTheme.typography.titleLarge,
                        onBackClick = onBack,
                        backButtonTestTag = "homework_back_button",
                        showDemoBadge = isDemoSession,
                        applySystemTopInsets = true,
                        headerTestTag = "homework_header",
                        horizontalPadding = 0.dp,
                        topSpacingAfterInset = 0.dp,
                        bottomSpacing = 0.dp,
                    )
                }

                if (isOffline) {
                    item(key = "offline_banner") { OfflineBanner(onRetry = onRefresh) }
                }

                if (requiresAppUpdate) {
                    item(key = "app_update") { DesignUpdateRequiredCard() }
                    return@LazyColumn
                }

                when (diaryState) {
                    ScreenDataState.Loading -> item(key = "loading") {
                        DesignLoadingSkeletonList(testTag = "homework_loading_skeleton", cardCount = 3)
                    }

                    ScreenDataState.Empty -> item(key = "empty") {
                        EmptyState(
                            icon = Icons.AutoMirrored.Rounded.MenuBook,
                            title = stringResource(R.string.empty_homework_title),
                            subtitle = stringResource(R.string.empty_homework_subtitle),
                            testTag = "homework_empty_state",
                        )
                    }

                    ScreenDataState.Error -> item(key = "error") {
                        DesignDataErrorState(
                            onRetry = onRetry,
                            cardTestTag = "homework_error_state",
                            retryTestTag = "homework_retry_button",
                            errorKind = dataErrorKind,
                        )
                    }

                    is ScreenDataState.Content -> {
                        item(key = "summary_strip") {
                            HomeworkSummaryHeaderCard(
                                counts = summaryCounts,
                                weeklyProgress = weeklyProgress,
                                activeSummaryFilter = activeSummaryFilter,
                                onSelectSummaryFilter = { activeSummaryFilter = it },
                            )
                        }

                        item(key = "weekly_pdf_export") {
                            var pdfShareError by remember { mutableStateOf(false) }
                            SecondaryButton(
                                text = stringResource(R.string.homework_weekly_pdf_button),
                                icon = Icons.Rounded.PictureAsPdf,
                                onClick = {
                                    val childName = selectedChild?.child?.displayName(isHindi)?.takeIf { it.isNotBlank() } ?: "Student"
                                    val schoolName = selectedChild?.child?.displaySchool(isHindi)?.takeIf { it.isNotBlank() } ?: "Weekly Homework"
                                    val classText = selectedChild?.child?.let {
                                        ParentDisplayFormatters.formatClassAndRoll(it.className, it.section, it.rollNumber, isHindi)
                                    }.orEmpty().let { cls ->
                                        when {
                                            cls.isNotBlank() && !selectedSubject.isNullOrBlank() -> "$cls · $selectedSubject"
                                            cls.isNotBlank() -> cls
                                            !selectedSubject.isNullOrBlank() -> selectedSubject.orEmpty()
                                            else -> "All Subjects"
                                        }
                                    }
                                    val pdfBytes = ParentSchedulePdfExports.buildWeeklyHomeworkPdfBytes(
                                        childName = childName,
                                        schoolName = schoolName,
                                        classLabel = classText,
                                        entries = effectiveEntries,
                                        doneIds = doneEntryIds,
                                        context = context,
                                        isHindi = isHindi,
                                    )
                                    val shared = ParentReportPdfGenerator.writePdfAndShare(
                                        context = context,
                                        fileName = "Weekly_Homework_Plan",
                                        pdfBytes = pdfBytes,
                                        chooserTitle = shareChooserTitle,
                                        shareSubject = "Weekly Homework & Diary Plan PDF",
                                        shareText = "Weekly homework summary attached.",
                                    )
                                    pdfShareError = !shared
                                },
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "homework_weekly_pdf_button",
                            )
                            if (pdfShareError) {
                                Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
                                StatusMessageBox(
                                    tone = StatusTone.WARNING,
                                    message = parentUiStr(isHindi, "PDF साझा करने के लिए कोई ऐप उपलब्ध नहीं है।", "Could not open a PDF app to share this plan."),
                                )
                            }
                        }

                        item(key = "search_box") {
                            FormField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                label = stringResource(R.string.homework_search_label),
                                placeholder = stringResource(R.string.homework_search_hint),
                                singleLine = true,
                                leadingIcon = {
                                    Icon(imageVector = Icons.Rounded.Search, contentDescription = null)
                                },
                                trailingIcon = if (searchQuery.isNotEmpty()) {
                                    {
                                        IconButton(
                                            onClick = { searchQuery = "" },
                                            modifier = Modifier.minimumInteractiveComponentSize(),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = stringResource(R.string.homework_clear_search_cd),
                                            )
                                        }
                                    }
                                } else {
                                    null
                                },
                                testTag = "homework_search_input",
                            )
                        }

                    item(key = "kind_chips") {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            HomeworkFilterChipItem(
                                label = stringResource(R.string.homework_filter_all),
                                selected = activeFilter == HomeworkFilter.ALL,
                                testTag = "homework_filter_all",
                                onClick = { activeFilter = HomeworkFilter.ALL },
                            )
                            HomeworkFilterChipItem(
                                label = stringResource(R.string.homework_filter_homework),
                                selected = activeFilter == HomeworkFilter.HOMEWORK,
                                testTag = "homework_filter_homework",
                                onClick = { activeFilter = HomeworkFilter.HOMEWORK },
                            )
                            HomeworkFilterChipItem(
                                label = stringResource(R.string.homework_filter_notes),
                                selected = activeFilter == HomeworkFilter.NOTES,
                                testTag = "homework_filter_notes",
                                onClick = { activeFilter = HomeworkFilter.NOTES },
                            )
                            val unreadCount = sourceEntries.count { it.id in unreadDiaryIds }
                            HomeworkFilterChipItem(
                                label = "${stringResource(R.string.homework_filter_unread)} ($unreadCount)",
                                selected = activeFilter == HomeworkFilter.UNREAD,
                                testTag = "homework_filter_unread",
                                onClick = {
                                    activeFilter = if (activeFilter == HomeworkFilter.UNREAD) {
                                        HomeworkFilter.ALL
                                    } else {
                                        HomeworkFilter.UNREAD
                                    }
                                },
                            )
                        }
                    }

                    if (distinctSubjects.isNotEmpty()) {
                        item(key = "subject_chips") {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                item(key = "sub_all") {
                                    HomeworkFilterChipItem(
                                        label = stringResource(R.string.homework_subject_all),
                                        selected = selectedSubject == null,
                                        testTag = "homework_subject_chip_all",
                                        onClick = { selectedSubject = null },
                                    )
                                }
                                items(distinctSubjects, key = { "sub_$it" }) { subj ->
                                    HomeworkFilterChipItem(
                                        label = subj,
                                        selected = selectedSubject == subj,
                                        testTag = "homework_subject_chip_$subj",
                                        onClick = {
                                            selectedSubject = if (selectedSubject == subj) null else subj
                                        },
                                    )
                                }
                            }
                        }
                    }

                        if (grouped.totalVisibleCount == 0) {
                            item(key = "no_match") {
                                val hasActiveFilters = activeSummaryFilter != HomeworkSummaryFilter.ALL ||
                                    selectedSubject != null ||
                                    searchQuery.isNotBlank() ||
                                    activeFilter != HomeworkFilter.ALL
                                EmptyState(
                                    icon = Icons.AutoMirrored.Rounded.MenuBook,
                                    title = stringResource(R.string.homework_no_match_title),
                                    subtitle = stringResource(R.string.homework_no_match_subtitle),
                                    actionLabel = if (hasActiveFilters) {
                                        stringResource(R.string.homework_filter_reset_button)
                                    } else {
                                        null
                                    },
                                    onActionClick = if (hasActiveFilters) {
                                        {
                                            activeFilter = HomeworkFilter.ALL
                                            activeSummaryFilter = HomeworkSummaryFilter.ALL
                                            selectedSubject = null
                                            searchQuery = ""
                                        }
                                    } else {
                                        null
                                    },
                                    actionTestTag = "homework_clear_filters_button",
                                    testTag = "homework_empty_state",
                                )
                            }
                        } else {
                        fun addBucket(
                            keyPrefix: String,
                            headerTitle: String,
                            entries: List<DiaryEntry>,
                            isDoneSection: Boolean = false,
                        ) {
                            if (entries.isEmpty()) return
                            item(key = "hdr_$keyPrefix") {
                                HomeworkGroupHeader(title = headerTitle, testTag = "homework_group_$keyPrefix")
                            }
                            itemsIndexed(entries, key = { idx, it -> "${keyPrefix}_${it.id}_$idx" }) { _, entry ->
                                UpgradedHomeworkEntryCard(
                                    entry = entry,
                                    isHindi = isHindi,
                                    isDemoSession = isDemoSession,
                                    nowMs = nowMs,
                                    isDone = isDoneSection,
                                    isUnread = entry.id in unreadDiaryIds,
                                    onToggleDone = { nextDone -> onToggleDone(entry, nextDone) },
                                    onClick = { onOpenDiaryDetail(entry) },
                                )
                            }
                        }

                        addBucket("overdue", labelOverdue, grouped.overdue)
                        addBucket("today", labelToday, grouped.today)
                        addBucket("tomorrow", labelTomorrow, grouped.tomorrow)
                        addBucket("this_week", labelThisWeek, grouped.thisWeek)
                        addBucket("later", labelLater, grouped.later)

                        if (grouped.older.isNotEmpty()) {
                            item(key = "older_toggle") {
                                HomeworkCollapsibleHeader(
                                    title = stringResource(R.string.homework_group_older, grouped.older.size),
                                    expanded = showOlder,
                                    testTag = "homework_older_toggle",
                                    onClick = { showOlder = !showOlder },
                                )
                            }
                            if (showOlder) {
                                itemsIndexed(grouped.older, key = { idx, it -> "older_${it.id}_$idx" }) { _, entry ->
                                    UpgradedHomeworkEntryCard(
                                        entry = entry,
                                        isHindi = isHindi,
                                        isDemoSession = isDemoSession,
                                        nowMs = nowMs,
                                        isDone = false,
                                        isUnread = entry.id in unreadDiaryIds,
                                        onToggleDone = { nextDone -> onToggleDone(entry, nextDone) },
                                        onClick = { onOpenDiaryDetail(entry) },
                                    )
                                }
                            }
                        }

                        if (grouped.completed.isNotEmpty()) {
                            item(key = "completed_toggle") {
                                HomeworkCollapsibleHeader(
                                    title = stringResource(R.string.homework_group_completed, grouped.completed.size),
                                    expanded = showCompleted,
                                    testTag = "homework_completed_toggle",
                                    onClick = { showCompleted = !showCompleted },
                                )
                            }
                            if (showCompleted) {
                                itemsIndexed(grouped.completed, key = { idx, it -> "done_${it.id}_$idx" }) { _, entry ->
                                    UpgradedHomeworkEntryCard(
                                        entry = entry,
                                        isHindi = isHindi,
                                        isDemoSession = isDemoSession,
                                        nowMs = nowMs,
                                        isDone = true,
                                        isUnread = false,
                                        onToggleDone = { nextDone -> onToggleDone(entry, nextDone) },
                                        onClick = { onOpenDiaryDetail(entry) },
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
}

@Composable
private fun HomeworkCollapsibleHeader(
    title: String,
    expanded: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(DesignTokens.Radius.card),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = DesignTokens.Spacing.xs),
            )
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun HomeworkFilterChipItem(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text = label, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        shape = RoundedCornerShape(DesignTokens.Radius.button),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag),
    )
}
