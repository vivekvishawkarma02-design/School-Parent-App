package com.example.parent.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.saveable.rememberSaveable
import com.example.parent.R
import com.example.parent.data.DataErrorKind
import com.example.parent.model.ChildSummary
import com.example.parent.model.DiaryEntry
import com.example.parent.model.NoticeItem
import com.example.parent.model.ParentFeedbackCategory
import com.example.parent.ui.design.DesignDataErrorState
import com.example.parent.ui.design.DesignLoadingSkeletonList
import com.example.parent.ui.design.DesignSegmentButton
import com.example.parent.ui.design.DesignStatusChip
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.DesignUpdateRequiredCard
import com.example.parent.ui.design.EmptyState
import com.example.parent.ui.design.FormField
import com.example.parent.ui.design.InfoCard
import com.example.parent.ui.design.OfflineBanner
import com.example.parent.ui.design.ScreenScaffold
import com.example.parent.ui.design.SecondaryButton
import com.example.parent.ui.state.ScreenDataState
import com.example.parent.ui.theme.AppTopHeader
import com.example.parent.ui.theme.DemoBadge
import com.example.parent.ui.theme.ParentDisplayFormatters
import com.example.parent.ui.theme.StatusTone
import com.example.parent.model.i18n.parentUiStr

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NoticesAndDiaryScreen(
    notices: List<NoticeItem>,
    diaryEntries: List<DiaryEntry>,
    isHindi: Boolean,
    onOpenNoticeDetail: (NoticeItem) -> Unit,
    onOpenDiaryDetail: (DiaryEntry) -> Unit,
    modifier: Modifier = Modifier,
    selectedChild: ChildSummary? = null,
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
    isOffline: Boolean = false,
) {
    var selectedSegment by rememberSaveable { mutableIntStateOf(initialSegment.coerceIn(0, 1)) }
    var showFeedbackSheet by rememberSaveable { mutableStateOf(false) }
    var noticeQuery by rememberSaveable { mutableStateOf("") }
    var noticeFilter by rememberSaveable { mutableStateOf(NoticeFilterKind.ALL) }
    var diaryQuery by rememberSaveable { mutableStateOf("") }
    var diaryFilter by rememberSaveable { mutableStateOf(DiaryFilterKind.ALL) }
    val loadedNotices = (noticesState as? ScreenDataState.Content)?.data.orEmpty()
    val sortedNotices = remember(loadedNotices) {
        loadedNotices.sortedWith(
            compareByDescending<NoticeItem> { it.pinned }
                .thenByDescending { it.publishedAtMs ?: Long.MIN_VALUE },
        )
    }
    val unreadCount = remember(sortedNotices, readNoticeIds) {
        if (readNoticeIds != null) {
            sortedNotices.count { it.id.isNotBlank() && it.id !in readNoticeIds }
        } else {
            0
        }
    }
    val filteredNotices = remember(sortedNotices, noticeQuery, noticeFilter, readNoticeIds, isHindi) {
        ScreenViewStateMappers.filterNotices(
            notices = sortedNotices,
            query = noticeQuery,
            filter = noticeFilter,
            readNoticeIds = readNoticeIds,
            isHindi = isHindi,
        )
    }
    val loadedDiaryEntries = (diaryState as? ScreenDataState.Content)?.data.orEmpty()
    val filteredDiary = remember(loadedDiaryEntries, diaryQuery, diaryFilter, isHindi) {
        ScreenViewStateMappers.filterDiaryEntries(
            entries = loadedDiaryEntries,
            query = diaryQuery,
            filter = diaryFilter,
            isHindi = isHindi,
            maxCount = ScreenViewStateMappers.MAX_DIARY_ENTRIES,
        )
    }

    LaunchedEffect(initialSegment) {
        selectedSegment = initialSegment.coerceIn(0, 1)
    }

    ScreenScaffold(modifier = modifier) { scrollBottomPadding ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .testTag("notices_pull_refresh"),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("notices_list"),
                contentPadding = PaddingValues(
                    start = DesignTokens.Spacing.screenMargin,
                    end = DesignTokens.Spacing.screenMargin,
                    top = DesignTokens.Spacing.sm,
                    bottom = scrollBottomPadding,
                ),
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm),
            ) {
                item(key = "header") {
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

                if (isOffline) {
                    item(key = "offline_banner") {
                        OfflineBanner(onRetry = onRefresh)
                    }
                }

                item(key = "segment_bar") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                    ) {
                        DesignSegmentButton(
                            label = stringResource(R.string.tab_notices),
                            selected = selectedSegment == 0,
                            onClick = { selectedSegment = 0 },
                            testTag = "tab_notices_button",
                            modifier = Modifier.weight(1f),
                        )
                        DesignSegmentButton(
                            label = stringResource(R.string.tab_diary),
                            selected = selectedSegment == 1,
                            onClick = { selectedSegment = 1 },
                            testTag = "tab_diary_button",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                if (requiresAppUpdate) {
                    item(key = "app_update") {
                        DesignUpdateRequiredCard()
                    }
                    return@LazyColumn
                }

                if (selectedSegment == 0) {
                    when (noticesState) {
                        ScreenDataState.Loading -> item(key = "notices_loading") {
                            DesignLoadingSkeletonList(
                                testTag = "notices_loading_skeleton",
                                cardCount = 3,
                            )
                        }

                        ScreenDataState.Empty -> item(key = "notices_empty") {
                            EmptyState(
                                icon = Icons.Rounded.Campaign,
                                title = stringResource(R.string.empty_notices_title),
                                subtitle = stringResource(R.string.empty_notices_subtitle),
                                testTag = "notices_empty_state",
                            )
                        }

                        ScreenDataState.Error -> item(key = "notices_error") {
                            DesignDataErrorState(
                                onRetry = onRetry,
                                cardTestTag = "notices_error_state",
                                retryTestTag = "notices_retry_button",
                                errorKind = dataErrorKind,
                            )
                        }

                        is ScreenDataState.Content -> {
                            item(key = "notices_search") {
                                FormField(
                                    value = noticeQuery,
                                    onValueChange = { noticeQuery = it },
                                    label = stringResource(R.string.notices_search_label),
                                    placeholder = stringResource(R.string.notices_search_placeholder),
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Search,
                                            contentDescription = null,
                                        )
                                    },
                                    trailingIcon = if (noticeQuery.isNotEmpty()) {
                                        {
                                            IconButton(
                                                onClick = { noticeQuery = "" },
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("notices_search_clear_button"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = stringResource(R.string.cd_clear_search),
                                                )
                                            }
                                        }
                                    } else {
                                        null
                                    },
                                    testTag = "notices_search_input",
                                )
                            }
                            item(key = "notices_filters") {
                                LazyRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                                ) {
                                    item(key = "notice_filter_all") {
                                        DiaryFilterChip(
                                            label = stringResource(R.string.notices_filter_all),
                                            selected = noticeFilter == NoticeFilterKind.ALL,
                                            testTag = "notices_filter_all_chip",
                                            onClick = { noticeFilter = NoticeFilterKind.ALL },
                                        )
                                    }
                                    item(key = "notice_filter_important") {
                                        DiaryFilterChip(
                                            label = stringResource(R.string.notices_filter_important),
                                            selected = noticeFilter == NoticeFilterKind.IMPORTANT,
                                            testTag = "notices_filter_important_chip",
                                            onClick = { noticeFilter = NoticeFilterKind.IMPORTANT },
                                        )
                                    }
                                    item(key = "notice_filter_pinned") {
                                        DiaryFilterChip(
                                            label = stringResource(R.string.notices_filter_pinned),
                                            selected = noticeFilter == NoticeFilterKind.PINNED,
                                            testTag = "notices_filter_pinned_chip",
                                            onClick = { noticeFilter = NoticeFilterKind.PINNED },
                                        )
                                    }
                                    if (readNoticeIds != null) {
                                        item(key = "notice_filter_unread") {
                                            DiaryFilterChip(
                                                label = stringResource(R.string.notices_filter_unread),
                                                selected = noticeFilter == NoticeFilterKind.UNREAD,
                                                testTag = "notices_filter_unread_chip",
                                                onClick = { noticeFilter = NoticeFilterKind.UNREAD },
                                            )
                                        }
                                    }
                                }
                            }
                            if (readNoticeIds != null && onMarkAllRead != null && unreadCount > 0) {
                                item(key = "notices_unread_bar") {
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                                    ) {
                                        DesignStatusChip(
                                            text = stringResource(R.string.notices_unread_summary_format, unreadCount),
                                            tone = StatusTone.INFO,
                                            testTag = "notices_unread_summary_chip",
                                            modifier = Modifier.align(Alignment.CenterVertically),
                                        )
                                        SecondaryButton(
                                            text = stringResource(R.string.notices_mark_all_read),
                                            onClick = onMarkAllRead,
                                            testTag = "notices_mark_all_read_button",
                                        )
                                    }
                                }
                            }
                            if (filteredNotices.isEmpty()) {
                                item(key = "notices_no_match") {
                                    EmptyState(
                                        icon = Icons.Rounded.Campaign,
                                        title = stringResource(R.string.notices_no_match_title),
                                        subtitle = stringResource(R.string.notices_no_match_subtitle),
                                        actionLabel = stringResource(R.string.notices_reset_filters),
                                        onActionClick = {
                                            noticeQuery = ""
                                            noticeFilter = NoticeFilterKind.ALL
                                        },
                                        actionTestTag = "notices_reset_filters_button",
                                        testTag = "notices_no_match_state",
                                    )
                                }
                            } else {
                                itemsIndexed(
                                    items = filteredNotices,
                                    key = { idx, notice -> "notice_${notice.id}_$idx" },
                                ) { _, notice ->
                                    val isUnread = readNoticeIds != null &&
                                        notice.id.isNotBlank() &&
                                        notice.id !in readNoticeIds
                                    NoticeListCard(
                                        notice = notice,
                                        isUnread = isUnread,
                                        isHindi = isHindi,
                                        isDemoSession = isDemoSession,
                                        onClick = { onOpenNoticeDetail(notice) },
                                    )
                                }
                            }
                        }
                    }
                } else {
                    when (diaryState) {
                        ScreenDataState.Loading -> item(key = "diary_loading") {
                            DesignLoadingSkeletonList(
                                testTag = "notices_loading_skeleton",
                                cardCount = 3,
                            )
                        }

                        ScreenDataState.Empty -> item(key = "diary_empty") {
                            EmptyState(
                                icon = Icons.AutoMirrored.Rounded.MenuBook,
                                title = stringResource(R.string.empty_diary_title),
                                subtitle = stringResource(R.string.empty_diary_subtitle),
                                testTag = "diary_empty_state",
                            )
                        }

                        ScreenDataState.Error -> item(key = "diary_error") {
                            DesignDataErrorState(
                                onRetry = onRetry,
                                cardTestTag = "notices_error_state",
                                retryTestTag = "notices_retry_button",
                                errorKind = dataErrorKind,
                            )
                        }

                        is ScreenDataState.Content -> {
                            if (onOpenHomework != null) {
                                item(key = "open_homework") {
                                    SecondaryButton(
                                        text = stringResource(R.string.notices_open_homework_button),
                                        onClick = onOpenHomework,
                                        modifier = Modifier.fillMaxWidth(),
                                        testTag = "notices_open_homework_button",
                                    )
                                }
                            }

                            item(key = "diary_search") {
                                FormField(
                                    value = diaryQuery,
                                    onValueChange = { diaryQuery = it },
                                    label = stringResource(R.string.diary_search_label),
                                    placeholder = stringResource(R.string.diary_search_placeholder),
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Search,
                                            contentDescription = null,
                                        )
                                    },
                                    trailingIcon = if (diaryQuery.isNotEmpty()) {
                                        {
                                            IconButton(
                                                onClick = { diaryQuery = "" },
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("diary_search_clear_button"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = stringResource(R.string.cd_clear_search),
                                                )
                                            }
                                        }
                                    } else {
                                        null
                                    },
                                    testTag = "diary_search_input",
                                )
                            }

                            item(key = "diary_filters") {
                                LazyRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                                ) {
                                    item(key = "filter_all") {
                                        DiaryFilterChip(
                                            label = stringResource(R.string.diary_filter_all),
                                            selected = diaryFilter == DiaryFilterKind.ALL,
                                            testTag = "diary_filter_all_chip",
                                            onClick = { diaryFilter = DiaryFilterKind.ALL },
                                        )
                                    }
                                    item(key = "filter_hw") {
                                        DiaryFilterChip(
                                            label = stringResource(R.string.diary_filter_homework),
                                            selected = diaryFilter == DiaryFilterKind.HOMEWORK,
                                            testTag = "diary_filter_homework_chip",
                                            onClick = { diaryFilter = DiaryFilterKind.HOMEWORK },
                                        )
                                    }
                                    item(key = "filter_note") {
                                        DiaryFilterChip(
                                            label = stringResource(R.string.diary_filter_notes),
                                            selected = diaryFilter == DiaryFilterKind.NOTE,
                                            testTag = "diary_filter_notes_chip",
                                            onClick = { diaryFilter = DiaryFilterKind.NOTE },
                                        )
                                    }
                                }
                            }


                            if (filteredDiary.isEmpty()) {
                                item(key = "diary_no_match") {
                                    EmptyState(
                                        icon = Icons.AutoMirrored.Rounded.MenuBook,
                                        title = stringResource(R.string.diary_no_match_title),
                                        subtitle = stringResource(R.string.diary_no_match_subtitle),
                                        actionLabel = stringResource(R.string.diary_reset_filters),
                                        onActionClick = {
                                            diaryQuery = ""
                                            diaryFilter = DiaryFilterKind.ALL
                                        },
                                        actionTestTag = "diary_reset_filters_button",
                                        testTag = "diary_no_match_state",
                                    )
                                }
                            } else {
                                itemsIndexed(
                                    items = filteredDiary,
                                    key = { idx, entry -> "diary_${entry.id}_$idx" },
                                ) { _, entry ->
                                    DiaryListCard(
                                        entry = entry,
                                        isHindi = isHindi,
                                        isDemoSession = isDemoSession,
                                        onClick = { onOpenDiaryDetail(entry) },
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "notices_feedback_desk_card") {
                    InfoCard(
                        elevated = false,
                        testTag = "notices_feedback_desk_card",
                    ) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs)) {
                                Text(
                                    text = parentUiStr(isHindi, "स्कूल डेस्क, फ़ीडबैक व अवकाश", "Feedback, Leave & School Desk"),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = parentUiStr(isHindi, "अवकाश अनुरोध, फ़ीस/बस प्रश्न या उत्तर ट्रैक करें।", "Send leave dates, feedback or track school office replies."),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            SecondaryButton(
                                text = parentUiStr(isHindi, "डेस्क खोलें", "Open Desk"),
                                onClick = { showFeedbackSheet = true },
                                testTag = "notices_open_feedback_desk_button",
                            )
                        }
                    }
                }
            }
        }
    }

    if (showFeedbackSheet) {
        ParentFeedbackModalSheet(
            summary = selectedChild,
            isHindi = isHindi,
            initialCategory = ParentFeedbackCategory.GENERAL,
            onDismiss = { showFeedbackSheet = false },
        )
    }
}

@Composable
private fun DiaryFilterChip(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    val allowTwoLines = LocalDensity.current.fontScale >= 1.5f
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                maxLines = if (allowTwoLines) 2 else 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NoticeListCard(
    notice: NoticeItem,
    isUnread: Boolean,
    isHindi: Boolean,
    isDemoSession: Boolean,
    onClick: () -> Unit,
) {
    InfoCard(
        elevated = false,
        onClick = onClick,
        testTag = "notice_card_${notice.id}",
    ) {
        val rawCategory = (parentUiStr(isHindi, notice.categoryHi, notice.categoryEn)).trim()
        val noticeCategoryLabel = when {
            notice.isImportant -> stringResource(R.string.priority_important)
            rawCategory.isNotBlank() -> rawCategory
            else -> notice.kind.trim()
        }
        val formattedNoticeDate = ParentDisplayFormatters.formatDate(
            raw = notice.dateLabel,
            isHindi = isHindi,
        ).takeIf { it.isNotBlank() && it != "—" }

        if (notice.pinned || isUnread || noticeCategoryLabel.isNotBlank() || formattedNoticeDate != null) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
                    verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
                ) {
                    if (isUnread) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .align(Alignment.CenterVertically)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                        )
                        DesignStatusChip(
                            text = stringResource(R.string.notice_unread_badge),
                            tone = StatusTone.INFO,
                            testTag = "notice_unread_dot_${notice.id}",
                        )
                    }
                    if (notice.pinned) {
                        DesignStatusChip(
                            text = stringResource(R.string.notice_pinned_badge),
                            tone = StatusTone.WARNING,
                            icon = Icons.Rounded.PushPin,
                            testTag = "notice_pinned_badge_${notice.id}",
                        )
                    }
                    val noticeContext = androidx.compose.ui.platform.LocalContext.current
                    if (com.example.parent.data.ParentSuiteLocalPrefs.isCircularAcknowledged(noticeContext, notice.id)) {
                        DesignStatusChip(
                            text = stringResource(R.string.circular_acknowledged_badge),
                            tone = StatusTone.SUCCESS,
                            testTag = "notice_acknowledged_badge_${notice.id}",
                        )
                    }
                    if (noticeCategoryLabel.isNotBlank()) {
                        DesignStatusChip(
                            text = noticeCategoryLabel,
                            tone = if (notice.isImportant) StatusTone.DANGER else StatusTone.INFO,
                        )
                    }
                }
                if (formattedNoticeDate != null) {
                    Text(
                        text = formattedNoticeDate,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterVertically),
                    )
                }
            }
            Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
        }
        Text(
            text = parentUiStr(isHindi, notice.titleHi, notice.titleEn),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        val noticeBody = (parentUiStr(isHindi, notice.bodyHi, notice.bodyEn)).trim()
        if (noticeBody.isNotBlank()) {
            Spacer(modifier = Modifier.height(DesignTokens.Spacing.xxs))
            Text(
                text = noticeBody,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
        ) {
            if (isDemoSession) {
                DemoBadge()
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.tap_to_view),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DiaryListCard(
    entry: DiaryEntry,
    isHindi: Boolean,
    isDemoSession: Boolean,
    onClick: () -> Unit,
) {
    InfoCard(
        elevated = false,
        onClick = onClick,
        testTag = "diary_card_${entry.id}",
    ) {
        val diarySubject = (parentUiStr(isHindi, entry.subjectHi, entry.subjectEn)).trim()
        val formattedDiaryDue = ParentDisplayFormatters.formatDate(
            raw = entry.dueDate,
            isHindi = isHindi,
        ).takeIf { it.isNotBlank() && it != "—" }
        val formattedAssigned = ParentDisplayFormatters.formatDate(
            raw = entry.assignedDate,
            isHindi = isHindi,
        ).takeIf { it.isNotBlank() && it != "—" }

        if (diarySubject.isNotBlank() || entry.hasAttachment || formattedDiaryDue != null || formattedAssigned != null) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
                    verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
                ) {
                    if (diarySubject.isNotBlank()) {
                        DesignStatusChip(
                            text = diarySubject,
                            tone = StatusTone.INFO,
                        )
                    }
                    if (entry.hasAttachment) {
                        DesignStatusChip(
                            text = stringResource(R.string.diary_attachment_badge),
                            tone = StatusTone.NEUTRAL,
                            icon = Icons.Rounded.AttachFile,
                            testTag = "diary_attachment_badge_${entry.id}",
                        )
                    }
                }
                if (formattedDiaryDue != null) {
                    Text(
                        text = stringResource(R.string.diary_due_date_format, formattedDiaryDue),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.align(Alignment.CenterVertically),
                    )
                } else if (formattedAssigned != null) {
                    Text(
                        text = stringResource(R.string.diary_assigned_date_format, formattedAssigned),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.align(Alignment.CenterVertically),
                    )
                }
            }
            Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
        }
        Text(
            text = parentUiStr(isHindi, entry.titleHi, entry.titleEn),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        val diaryDescription = (parentUiStr(isHindi, entry.descriptionHi, entry.descriptionEn)).trim()
        if (diaryDescription.isNotBlank()) {
            Spacer(modifier = Modifier.height(DesignTokens.Spacing.xxs))
            val segments = ParentDisplayFormatters.parseDiaryLines(diaryDescription)
            if (segments.any { it.prefix != null }) {
                Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs)) {
                    segments.take(3).forEach { seg ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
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
        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
        ) {
            if (isDemoSession) {
                DemoBadge()
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.tap_to_view),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}
