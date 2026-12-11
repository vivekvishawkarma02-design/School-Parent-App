package com.example.parent.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.parent.R
import com.example.parent.data.DataErrorKind
import com.example.parent.data.DiaryDueBadge
import com.example.parent.data.DiaryDueClassifier
import com.example.parent.model.DiaryEntry
import com.example.parent.model.DiaryKind
import com.example.parent.ui.state.ScreenDataState
import com.example.parent.ui.theme.AppTopHeader
import com.example.parent.ui.theme.DemoBadge
import com.example.parent.ui.theme.GlassAppUpdateRequiredCard
import com.example.parent.ui.theme.GlassEmptyStateCard
import com.example.parent.ui.theme.GlassErrorStateCard
import com.example.parent.ui.theme.GlassLoadingStateList
import com.example.parent.ui.theme.LiquidGlassCard
import com.example.parent.ui.theme.LocalReduceMotion
import com.example.parent.ui.theme.ParentDisplayFormatters
import com.example.parent.ui.theme.StaggeredGlassEntrance
import com.example.parent.ui.theme.StatusChip
import com.example.parent.ui.theme.StatusTone
import com.example.parent.ui.theme.rememberScrollBottomPadding
import com.example.parent.ui.theme.systemBottomInsetPaddingIfNotConsumed
import com.example.parent.ui.theme.systemHorizontalCutoutPaddingIfNotConsumed

enum class HomeworkFilter {
    ALL,
    HOMEWORK,
    NOTES,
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
    nowMsProvider: () -> Long = System::currentTimeMillis,
) {
    BackHandler(onBack = onBack)
    var activeFilter by rememberSaveable { mutableStateOf(initialFilter) }
    val reduceMotion = LocalReduceMotion.current
    val scrollBottomPadding = rememberScrollBottomPadding()
    val nowMs = nowMsProvider()

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier
            .fillMaxSize()
            .systemHorizontalCutoutPaddingIfNotConsumed()
            .systemBottomInsetPaddingIfNotConsumed()
            .testTag("homework_pull_refresh"),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("homework_list"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = scrollBottomPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                AppTopHeader(
                    title = stringResource(R.string.homework_screen_title),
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

            item {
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
                }
            }

            item {
                if (requiresAppUpdate) {
                    GlassAppUpdateRequiredCard()
                    return@item
                }
                AnimatedContent(
                    targetState = diaryState,
                    transitionSpec = {
                        if (reduceMotion) {
                            fadeIn(snap()) togetherWith fadeOut(snap())
                        } else {
                            fadeIn() togetherWith fadeOut()
                        }
                    },
                    label = "homework_state_transition",
                ) { state ->
                    when (state) {
                        ScreenDataState.Loading -> GlassLoadingStateList(
                            testTag = "homework_loading_skeleton",
                            cardCount = 3,
                        )

                        ScreenDataState.Empty -> GlassEmptyStateCard(
                            icon = Icons.AutoMirrored.Rounded.MenuBook,
                            title = stringResource(R.string.empty_homework_title),
                            subtitle = stringResource(R.string.empty_homework_subtitle),
                            testTag = "homework_empty_state",
                        )

                        ScreenDataState.Error -> GlassErrorStateCard(
                            onRetry = onRetry,
                            cardTestTag = "homework_error_state",
                            retryTestTag = "homework_retry_button",
                            errorKind = dataErrorKind,
                        )

                        is ScreenDataState.Content -> {
                            val filtered = state.data.filter { entry ->
                                when (activeFilter) {
                                    HomeworkFilter.ALL -> true
                                    HomeworkFilter.HOMEWORK -> entry.kind == DiaryKind.HOMEWORK
                                    HomeworkFilter.NOTES -> entry.kind == DiaryKind.NOTE
                                }
                            }
                            if (filtered.isEmpty()) {
                                GlassEmptyStateCard(
                                    icon = Icons.AutoMirrored.Rounded.MenuBook,
                                    title = stringResource(R.string.empty_homework_title),
                                    subtitle = stringResource(R.string.empty_homework_subtitle),
                                    testTag = "homework_empty_state",
                                )
                            } else {
                                val groups = DiaryDueClassifier.groupByAssignedDate(filtered)
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    var animIndex = 0
                                    groups.forEach { group ->
                                        val formattedGroupDate = ParentDisplayFormatters.formatDate(
                                            raw = group.dateKey,
                                            isHindi = isHindi,
                                        ).takeIf { it.isNotBlank() && it != "—" }
                                        if (formattedGroupDate != null) {
                                            Text(
                                                text = formattedGroupDate,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onBackground,
                                                modifier = Modifier
                                                    .semantics { heading() }
                                                    .testTag("homework_date_group_${group.dateKey}"),
                                            )
                                        }
                                        group.entries.forEach { entry ->
                                            val currentIdx = animIndex++
                                            StaggeredGlassEntrance(index = currentIdx) {
                                                HomeworkEntryCard(
                                                    entry = entry,
                                                    isHindi = isHindi,
                                                    isDemoSession = isDemoSession,
                                                    nowMs = nowMs,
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
        label = { Text(text = label, maxLines = 1) },
        shape = RoundedCornerShape(14.dp),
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeworkEntryCard(
    entry: DiaryEntry,
    isHindi: Boolean,
    isDemoSession: Boolean,
    nowMs: Long,
    onClick: () -> Unit,
) {
    val subjectLabel = (if (isHindi) entry.subjectHi else entry.subjectEn).trim()
    val kindLabel = when (entry.kind) {
        DiaryKind.HOMEWORK -> stringResource(R.string.homework_kind_homework)
        DiaryKind.NOTE -> stringResource(R.string.homework_kind_note)
        DiaryKind.UNSPECIFIED -> stringResource(R.string.homework_kind_diary)
    }
    val kindTone = when (entry.kind) {
        DiaryKind.HOMEWORK -> StatusTone.INFO
        DiaryKind.NOTE -> StatusTone.NEUTRAL
        DiaryKind.UNSPECIFIED -> StatusTone.NEUTRAL
    }
    val dueBadge = DiaryDueClassifier.classifyDueDate(
        rawDueDate = entry.dueDate,
        nowMs = nowMs,
    )
    val formattedDueDate = ParentDisplayFormatters.formatDate(
        raw = entry.dueDate,
        isHindi = isHindi,
    ).takeIf { it.isNotBlank() && it != "—" }

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("homework_card_${entry.id}"),
        cornerRadius = 24.dp,
        onClick = onClick,
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (subjectLabel.isNotBlank()) {
                StatusChip(
                    text = subjectLabel,
                    tone = StatusTone.INFO,
                    cornerRadius = 10.dp,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    textStyle = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            StatusChip(
                text = kindLabel,
                tone = kindTone,
                cornerRadius = 10.dp,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                textStyle = MaterialTheme.typography.labelSmall,
                modifier = Modifier.testTag("homework_kind_badge_${entry.id}"),
            )
            when (dueBadge) {
                DiaryDueBadge.DUE_TODAY -> StatusChip(
                    text = stringResource(R.string.homework_due_today),
                    tone = StatusTone.WARNING,
                    cornerRadius = 10.dp,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    textStyle = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.testTag("homework_due_badge_${entry.id}"),
                )
                DiaryDueBadge.DUE_TOMORROW -> StatusChip(
                    text = stringResource(R.string.homework_due_tomorrow),
                    tone = StatusTone.INFO,
                    cornerRadius = 10.dp,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    textStyle = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.testTag("homework_due_badge_${entry.id}"),
                )
                DiaryDueBadge.OVERDUE -> StatusChip(
                    text = stringResource(R.string.homework_overdue),
                    tone = StatusTone.DANGER,
                    cornerRadius = 10.dp,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    textStyle = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.testTag("homework_due_badge_${entry.id}"),
                )
                DiaryDueBadge.NONE -> Unit
            }
        }

        if (formattedDueDate != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.diary_due_date_format, formattedDueDate),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary,
                fontWeight = FontWeight.SemiBold,
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (isHindi) entry.titleHi else entry.titleEn,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )

        val description = (if (isHindi) entry.descriptionHi else entry.descriptionEn).trim()
        if (description.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            val segments = ParentDisplayFormatters.parseDiaryLines(description)
            if (segments.any { it.prefix != null }) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    segments.take(4).forEach { seg ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (seg.prefix != null) {
                                Text(
                                    text = seg.prefix,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Text(
                                text = seg.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (isDemoSession) {
                DemoBadge()
            }
            Text(
                text = stringResource(R.string.tap_to_view),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
