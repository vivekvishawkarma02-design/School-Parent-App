package com.example.parent.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.parent.R
import com.example.parent.data.DataErrorKind
import com.example.parent.model.ChildEnrollmentStatus
import com.example.parent.model.CurriculumSubjectProgress
import com.example.parent.ui.design.DesignDataErrorState
import com.example.parent.ui.design.DesignLoadingSkeletonList
import com.example.parent.ui.design.DesignStatusChip
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.DesignUpdateRequiredCard
import com.example.parent.ui.design.EmptyState
import com.example.parent.ui.design.InfoCard
import com.example.parent.ui.design.OfflineBanner
import com.example.parent.ui.design.ProgressRing
import com.example.parent.ui.design.ScreenScaffold
import com.example.parent.ui.state.ScreenDataState
import com.example.parent.ui.theme.AppTopHeader
import com.example.parent.ui.theme.ParentDisplayFormatters
import com.example.parent.ui.theme.StatusMessageBox
import com.example.parent.ui.theme.StatusTone
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CurriculumScreen(
    curriculum: List<CurriculumSubjectProgress>,
    isHindi: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    curriculumState: ScreenDataState<List<CurriculumSubjectProgress>> =
        if (curriculum.isEmpty()) ScreenDataState.Empty else ScreenDataState.Content(curriculum),
    childStatus: ChildEnrollmentStatus = ChildEnrollmentStatus.ACTIVE,
    readOnlyUntilMs: Long? = null,
    leftDateLabel: String = "",
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onRetry: () -> Unit = {},
    isDemoSession: Boolean = true,
    requiresAppUpdate: Boolean = false,
    dataErrorKind: DataErrorKind = DataErrorKind.GENERIC,
    isOffline: Boolean = false,
) {
    BackHandler(onBack = onBack)

    ScreenScaffold(modifier = modifier) { scrollBottomPadding ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .testTag("curriculum_pull_refresh"),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("curriculum_list"),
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
                        title = stringResource(R.string.curriculum_screen_title),
                        titleStyle = MaterialTheme.typography.titleLarge,
                        onBackClick = onBack,
                        backButtonTestTag = "curriculum_back_button",
                        showDemoBadge = isDemoSession,
                        applySystemTopInsets = true,
                        headerTestTag = "curriculum_header",
                        horizontalPadding = 0.dp,
                        topSpacingAfterInset = 0.dp,
                        bottomSpacing = 0.dp,
                    )
                }

                if (isOffline) {
                    item(key = "offline_banner") { OfflineBanner(onRetry = onRefresh) }
                }

                if (childStatus == ChildEnrollmentStatus.LEFT) {
                    item(key = "left_banner") {
                        LeftChildBannerNotice(
                            readOnlyUntilMs = readOnlyUntilMs,
                            leftDateLabel = leftDateLabel,
                            isHindi = isHindi,
                            testTag = "curriculum_left_banner",
                        )
                    }
                }

                item(key = "disclaimer") {
                    StatusMessageBox(
                        tone = StatusTone.INFO,
                        title = stringResource(R.string.curriculum_disclaimer_title),
                        message = stringResource(R.string.curriculum_disclaimer_body),
                        icon = Icons.Rounded.Info,
                        iconContentDescription = stringResource(R.string.curriculum_disclaimer_title),
                        cornerRadius = DesignTokens.Radius.card,
                        testTag = "curriculum_class_disclaimer",
                    )
                }

                if (requiresAppUpdate) {
                    item(key = "app_update") { DesignUpdateRequiredCard() }
                    return@LazyColumn
                }

                when (curriculumState) {
                    ScreenDataState.Loading -> item(key = "loading") {
                        DesignLoadingSkeletonList(
                            testTag = "curriculum_loading_skeleton",
                            cardCount = 3,
                        )
                    }

                    ScreenDataState.Empty -> item(key = "empty") {
                        EmptyState(
                            icon = Icons.Rounded.AutoStories,
                            title = stringResource(R.string.curriculum_empty_title),
                            subtitle = stringResource(R.string.curriculum_empty_subtitle),
                            testTag = "curriculum_empty_state",
                        )
                    }

                    ScreenDataState.Error -> item(key = "error") {
                        DesignDataErrorState(
                            onRetry = onRetry,
                            cardTestTag = "curriculum_error_state",
                            retryTestTag = "curriculum_retry_button",
                            errorKind = dataErrorKind,
                        )
                    }

                    is ScreenDataState.Content -> {
                        val sorted = curriculumState.data.sortedBy { it.subject.lowercase(Locale.ROOT) }
                        if (sorted.isEmpty()) {
                            item(key = "empty_sorted") {
                                EmptyState(
                                    icon = Icons.Rounded.AutoStories,
                                    title = stringResource(R.string.curriculum_empty_title),
                                    subtitle = stringResource(R.string.curriculum_empty_subtitle),
                                    testTag = "curriculum_empty_state",
                                )
                            }
                        } else {
                            itemsIndexed(
                                items = sorted,
                                key = { idx, item -> "curriculum_${item.subject}_$idx" },
                            ) { idx, item ->
                                CurriculumSubjectCard(
                                    item = item,
                                    index = idx,
                                    isHindi = isHindi,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CurriculumSubjectCard(
    item: CurriculumSubjectProgress,
    index: Int,
    isHindi: Boolean,
) {
    val progressDesc = stringResource(
        R.string.cd_curriculum_progress_format,
        item.subject,
        item.percentDone,
    )
    val cleanNextTitle = item.nextChapterTitle.trim()
    val formattedEndDate = ParentDisplayFormatters.formatDate(
        raw = item.nextPlannedEnd,
        isHindi = isHindi,
    ).takeIf { it.isNotBlank() && it != "—" }

    InfoCard(
        elevated = false,
        testTag = "curriculum_subject_card_$index",
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
        ) {
            Text(
                text = item.subject,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .semantics { heading() },
            )
            if (!item.hasPlan) {
                DesignStatusChip(
                    text = stringResource(R.string.curriculum_no_plan_chip),
                    tone = StatusTone.NEUTRAL,
                    icon = Icons.Rounded.Info,
                    testTag = "curriculum_no_plan_badge_$index",
                )
            } else {
                DesignStatusChip(
                    text = stringResource(R.string.curriculum_percent_format, item.percentDone),
                    tone = if (item.percentDone >= 100) StatusTone.SUCCESS else StatusTone.INFO,
                    icon = if (item.percentDone >= 100) Icons.Rounded.CheckCircle else Icons.Rounded.AutoStories,
                    testTag = "curriculum_percent_badge_$index",
                )
            }
        }

        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))

        if (!item.hasPlan) {
            Text(
                text = stringResource(R.string.curriculum_no_plan_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (cleanNextTitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(DesignTokens.Spacing.xxs))
                Text(
                    text = stringResource(R.string.curriculum_next_chapter_format, cleanNextTitle),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (formattedEndDate != null) {
                Spacer(modifier = Modifier.height(DesignTokens.Spacing.xxs))
                Text(
                    text = stringResource(R.string.curriculum_planned_end_format, formattedEndDate),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        } else {
            val fraction = (item.percentDone / 100f).coerceIn(0f, 1f)
            val ringColor = if (item.percentDone >= 100) {
                MaterialTheme.colorScheme.tertiary
            } else {
                MaterialTheme.colorScheme.primary
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ProgressRing(
                    progress = fraction,
                    size = 56.dp,
                    strokeWidth = 5.dp,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    indicatorColor = ringColor,
                    contentDescriptionText = progressDesc,
                    testTag = "curriculum_progress_ring_$index",
                ) {
                    Text(
                        text = "${item.percentDone}%",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = ringColor,
                        maxLines = 1,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
                ) {
                    Text(
                        text = stringResource(
                            R.string.curriculum_chapters_format,
                            item.completedChapters,
                            item.totalChapters,
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (cleanNextTitle.isNotBlank()) {
                        Text(
                            text = stringResource(R.string.curriculum_next_chapter_format, cleanNextTitle),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (formattedEndDate != null) {
                        Text(
                            text = stringResource(R.string.curriculum_planned_end_format, formattedEndDate),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun LeftChildBannerNotice(
    readOnlyUntilMs: Long?,
    leftDateLabel: String,
    isHindi: Boolean,
    testTag: String,
) {
    val untilLabel = readOnlyUntilMs
        ?.takeIf { it > 0L }
        ?.let { ParentDisplayFormatters.formatDateMs(it, isHindi = isHindi) }
        .orEmpty()
    val bannerTitle = if (untilLabel.isNotBlank()) {
        stringResource(R.string.child_left_view_only_until_format, untilLabel)
    } else {
        stringResource(R.string.child_left_banner_title)
    }
    val bannerSubtitle = if (untilLabel.isBlank() && leftDateLabel.isNotBlank()) {
        stringResource(R.string.child_left_date_format, leftDateLabel)
    } else {
        ""
    }
    StatusMessageBox(
        tone = StatusTone.DANGER,
        title = bannerTitle,
        message = bannerSubtitle,
        icon = Icons.Rounded.WarningAmber,
        cornerRadius = DesignTokens.Radius.card,
        testTag = testTag,
    )
}
