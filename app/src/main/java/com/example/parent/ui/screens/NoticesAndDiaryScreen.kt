package com.example.parent.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.parent.R
import com.example.parent.data.DataErrorKind
import com.example.parent.model.DiaryEntry
import com.example.parent.model.NoticeItem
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NoticesAndDiaryScreen(
    notices: List<NoticeItem>,
    diaryEntries: List<DiaryEntry>,
    isHindi: Boolean,
    onOpenNoticeDetail: (NoticeItem) -> Unit,
    onOpenDiaryDetail: (DiaryEntry) -> Unit,
    modifier: Modifier = Modifier,
    noticesState: ScreenDataState<List<NoticeItem>> =
        if (notices.isEmpty()) ScreenDataState.Empty else ScreenDataState.Content(notices),
    diaryState: ScreenDataState<List<DiaryEntry>> =
        if (diaryEntries.isEmpty()) ScreenDataState.Empty else ScreenDataState.Content(diaryEntries),
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onRetry: () -> Unit = {},
    isDemoSession: Boolean = true,
    requiresAppUpdate: Boolean = false,
    dataErrorKind: DataErrorKind = DataErrorKind.GENERIC,
    initialSegment: Int = 0,
    readNoticeIds: Set<String>? = null,
    onMarkAllRead: (() -> Unit)? = null,
    onOpenHomework: (() -> Unit)? = null,
) {
    var selectedSegment by rememberSaveable { mutableIntStateOf(initialSegment.coerceIn(0, 1)) }
    LaunchedEffect(initialSegment) {
        selectedSegment = initialSegment.coerceIn(0, 1)
    }
    val reduceMotion = LocalReduceMotion.current
    val scrollBottomPadding = rememberScrollBottomPadding()

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier
            .fillMaxSize()
            .systemHorizontalCutoutPaddingIfNotConsumed()
            .systemBottomInsetPaddingIfNotConsumed()
            .testTag("notices_pull_refresh"),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("notices_list"),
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
                    title = stringResource(R.string.notices_diary_title),
                    titleStyle = MaterialTheme.typography.headlineSmall,
                    showDemoBadge = isDemoSession,
                    applySystemTopInsets = true,
                    headerTestTag = "notices_section_header",
                    horizontalPadding = 0.dp,
                    topSpacingAfterInset = 0.dp,
                    bottomSpacing = 0.dp,
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SegmentToggleChip(
                        label = stringResource(R.string.tab_notices),
                        selected = selectedSegment == 0,
                        testTag = "tab_notices_button",
                        onClick = { selectedSegment = 0 },
                        modifier = Modifier.weight(1f),
                    )
                    SegmentToggleChip(
                        label = stringResource(R.string.tab_diary),
                        selected = selectedSegment == 1,
                        testTag = "tab_diary_button",
                        onClick = { selectedSegment = 1 },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            item {
                if (requiresAppUpdate) {
                    GlassAppUpdateRequiredCard()
                    return@item
                }
                if (selectedSegment == 0) {
                    AnimatedContent(
                        targetState = noticesState,
                        transitionSpec = {
                            if (reduceMotion) {
                                fadeIn(snap()) togetherWith fadeOut(snap())
                            } else {
                                fadeIn() togetherWith fadeOut()
                            }
                        },
                        label = "notices_state_transition",
                    ) { state ->
                        when (state) {
                            ScreenDataState.Loading -> GlassLoadingStateList(
                                testTag = "notices_loading_skeleton",
                                cardCount = 3,
                            )

                            ScreenDataState.Empty -> GlassEmptyStateCard(
                                icon = Icons.Rounded.Campaign,
                                title = stringResource(R.string.empty_notices_title),
                                subtitle = stringResource(R.string.empty_notices_subtitle),
                                testTag = "notices_empty_state",
                            )

                            ScreenDataState.Error -> GlassErrorStateCard(
                                onRetry = onRetry,
                                cardTestTag = "notices_error_state",
                                retryTestTag = "notices_retry_button",
                                errorKind = dataErrorKind,
                            )

                            is ScreenDataState.Content -> {
                                val sortedNotices = state.data.sortedWith(
                                    compareByDescending<NoticeItem> { it.pinned }
                                        .thenByDescending { it.publishedAtMs ?: Long.MIN_VALUE },
                                )
                                val unreadCount = if (readNoticeIds != null) {
                                    sortedNotices.count { it.id.isNotBlank() && it.id !in readNoticeIds }
                                } else {
                                    0
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    if (readNoticeIds != null && onMarkAllRead != null && unreadCount > 0) {
                                        FlowRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            StatusChip(
                                                text = stringResource(R.string.notices_unread_summary_format, unreadCount),
                                                tone = StatusTone.INFO,
                                                cornerRadius = 10.dp,
                                                modifier = Modifier.testTag("notices_unread_summary_chip"),
                                            )
                                            OutlinedButton(
                                                onClick = onMarkAllRead,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("notices_mark_all_read_button"),
                                            ) {
                                                Text(text = stringResource(R.string.notices_mark_all_read))
                                            }
                                        }
                                    }
                                    sortedNotices.forEachIndexed { index, notice ->
                                        val isUnread = readNoticeIds != null &&
                                            notice.id.isNotBlank() &&
                                            notice.id !in readNoticeIds
                                        StaggeredGlassEntrance(index = index) {
                                            LiquidGlassCard(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("notice_card_${notice.id}"),
                                                elevated = false,
                                                cornerRadius = 24.dp,
                                                onClick = { onOpenNoticeDetail(notice) },
                                            ) {
                                                val noticeCategoryLabel = if (notice.isImportant) {
                                                    stringResource(R.string.priority_important)
                                                } else {
                                                    if (isHindi) notice.categoryHi else notice.categoryEn
                                                }
                                                val formattedNoticeDate = ParentDisplayFormatters.formatDate(
                                                    raw = notice.dateLabel,
                                                    isHindi = isHindi,
                                                ).takeIf { it.isNotBlank() && it != "—" }
                                                if (notice.pinned || isUnread || noticeCategoryLabel.isNotBlank() || formattedNoticeDate != null) {
                                                    FlowRow(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                                    ) {
                                                        FlowRow(
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                                        ) {
                                                            if (notice.pinned) {
                                                                StatusChip(
                                                                    text = stringResource(R.string.notice_pinned_badge),
                                                                    tone = StatusTone.WARNING,
                                                                    cornerRadius = 10.dp,
                                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                                    textStyle = MaterialTheme.typography.labelSmall,
                                                                    modifier = Modifier.testTag("notice_pinned_badge_${notice.id}"),
                                                                )
                                                            }
                                                            if (isUnread) {
                                                                StatusChip(
                                                                    text = stringResource(R.string.notice_unread_badge),
                                                                    tone = StatusTone.INFO,
                                                                    cornerRadius = 10.dp,
                                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                                    textStyle = MaterialTheme.typography.labelSmall,
                                                                    modifier = Modifier.testTag("notice_unread_dot_${notice.id}"),
                                                                )
                                                            }
                                                            if (noticeCategoryLabel.isNotBlank()) {
                                                                StatusChip(
                                                                    text = noticeCategoryLabel,
                                                                    tone = if (notice.isImportant) StatusTone.DANGER else StatusTone.INFO,
                                                                    cornerRadius = 10.dp,
                                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                                    textStyle = MaterialTheme.typography.labelSmall,
                                                                )
                                                            }
                                                        }
                                                        if (formattedNoticeDate != null) {
                                                            Text(
                                                                text = formattedNoticeDate,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            )
                                                        }
                                                    }
                                                }
                                                Spacer(modifier = Modifier.height(8.dp))
                                                Text(
                                                    text = if (isHindi) notice.titleHi else notice.titleEn,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                                val noticeBody = (if (isHindi) notice.bodyHi else notice.bodyEn).trim()
                                                if (noticeBody.isNotBlank()) {
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    Text(
                                                        text = noticeBody,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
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
                                    }
                                }
                            }
                        }
                    }
                } else {
                    AnimatedContent(
                        targetState = diaryState,
                        transitionSpec = {
                            if (reduceMotion) {
                                fadeIn(snap()) togetherWith fadeOut(snap())
                            } else {
                                fadeIn() togetherWith fadeOut()
                            }
                        },
                        label = "diary_state_transition",
                    ) { state ->
                        when (state) {
                            ScreenDataState.Loading -> GlassLoadingStateList(
                                testTag = "notices_loading_skeleton",
                                cardCount = 3,
                            )

                            ScreenDataState.Empty -> GlassEmptyStateCard(
                                icon = Icons.AutoMirrored.Rounded.MenuBook,
                                title = stringResource(R.string.empty_diary_title),
                                subtitle = stringResource(R.string.empty_diary_subtitle),
                                testTag = "diary_empty_state",
                            )

                            ScreenDataState.Error -> GlassErrorStateCard(
                                onRetry = onRetry,
                                cardTestTag = "notices_error_state",
                                retryTestTag = "notices_retry_button",
                                errorKind = dataErrorKind,
                            )

                            is ScreenDataState.Content -> {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    if (onOpenHomework != null) {
                                        OutlinedButton(
                                            onClick = onOpenHomework,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .minimumInteractiveComponentSize()
                                                .testTag("notices_open_homework_button"),
                                        ) {
                                            Text(text = stringResource(R.string.notices_open_homework_button))
                                        }
                                    }
                                    state.data.forEachIndexed { index, entry ->
                                        StaggeredGlassEntrance(index = index) {
                                            LiquidGlassCard(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("diary_card_${entry.id}"),
                                                cornerRadius = 24.dp,
                                                onClick = { onOpenDiaryDetail(entry) },
                                            ) {
                                                val diarySubject = if (isHindi) entry.subjectHi else entry.subjectEn
                                                val formattedDiaryDue = ParentDisplayFormatters.formatDate(
                                                    raw = entry.dueDate,
                                                    isHindi = isHindi,
                                                ).takeIf { it.isNotBlank() && it != "—" }
                                                val formattedAssigned = ParentDisplayFormatters.formatDate(
                                                    raw = entry.assignedDate,
                                                    isHindi = isHindi,
                                                ).takeIf { it.isNotBlank() && it != "—" }
                                                if (diarySubject.isNotBlank() || formattedDiaryDue != null || formattedAssigned != null) {
                                                    FlowRow(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                                    ) {
                                                        if (diarySubject.isNotBlank()) {
                                                            StatusChip(
                                                                text = diarySubject,
                                                                tone = StatusTone.INFO,
                                                                cornerRadius = 10.dp,
                                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                                textStyle = MaterialTheme.typography.labelSmall,
                                                                fontWeight = FontWeight.Bold,
                                                            )
                                                        }
                                                        if (formattedDiaryDue != null) {
                                                            Text(
                                                                text = stringResource(
                                                                    R.string.diary_due_date_format,
                                                                    formattedDiaryDue,
                                                                ),
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.tertiary,
                                                                fontWeight = FontWeight.SemiBold,
                                                            )
                                                        } else if (formattedAssigned != null) {
                                                            Text(
                                                                text = stringResource(
                                                                    R.string.diary_assigned_date_format,
                                                                    formattedAssigned,
                                                                ),
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                fontWeight = FontWeight.Medium,
                                                            )
                                                        }
                                                    }
                                                }
                                                Spacer(modifier = Modifier.height(8.dp))
                                                Text(
                                                    text = if (isHindi) entry.titleHi else entry.titleEn,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                                val diaryDescription = (if (isHindi) entry.descriptionHi else entry.descriptionEn).trim()
                                                if (diaryDescription.isNotBlank()) {
                                                    Spacer(modifier = Modifier.height(6.dp))
                                                    val segments = ParentDisplayFormatters.parseDiaryLines(diaryDescription)
                                                    if (segments.any { it.prefix != null }) {
                                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                            segments.take(3).forEach { seg ->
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
                                                                        maxLines = 2,
                                                                        overflow = TextOverflow.Ellipsis,
                                                                        modifier = Modifier.weight(1f),
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    } else {
                                                        Text(
                                                            text = diaryDescription,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 2,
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
private fun SegmentToggleChip(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilledTonalButton(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            contentColor = if (selected) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        ),
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .testTag(testTag),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
