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
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.parent.R
import com.example.parent.data.DataErrorKind
import com.example.parent.model.ChildEnrollmentStatus
import com.example.parent.model.CurriculumSubjectProgress
import com.example.parent.ui.state.ScreenDataState
import com.example.parent.ui.theme.AppTopHeader
import com.example.parent.ui.theme.GlassAppUpdateRequiredCard
import com.example.parent.ui.theme.GlassEmptyStateCard
import com.example.parent.ui.theme.GlassErrorStateCard
import com.example.parent.ui.theme.GlassLoadingStateList
import com.example.parent.ui.theme.LiquidGlassCard
import com.example.parent.ui.theme.LocalReduceMotion
import com.example.parent.ui.theme.ParentDisplayFormatters
import com.example.parent.ui.theme.StaggeredGlassEntrance
import com.example.parent.ui.theme.StatusChip
import com.example.parent.ui.theme.StatusMessageBox
import com.example.parent.ui.theme.StatusTone
import com.example.parent.ui.theme.rememberScrollBottomPadding
import com.example.parent.ui.theme.systemBottomInsetPaddingIfNotConsumed
import com.example.parent.ui.theme.systemHorizontalCutoutPaddingIfNotConsumed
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
) {
    BackHandler(onBack = onBack)
    val reduceMotion = LocalReduceMotion.current
    val scrollBottomPadding = rememberScrollBottomPadding()

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier
            .fillMaxSize()
            .systemHorizontalCutoutPaddingIfNotConsumed()
            .systemBottomInsetPaddingIfNotConsumed()
            .testTag("curriculum_pull_refresh"),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("curriculum_list"),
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

            if (childStatus == ChildEnrollmentStatus.LEFT) {
                item {
                    LeftChildBannerNotice(
                        readOnlyUntilMs = readOnlyUntilMs,
                        leftDateLabel = leftDateLabel,
                        isHindi = isHindi,
                        testTag = "curriculum_left_banner",
                    )
                }
            }

            item {
                StatusMessageBox(
                    tone = StatusTone.INFO,
                    title = stringResource(R.string.curriculum_disclaimer_title),
                    message = stringResource(R.string.curriculum_disclaimer_body),
                    icon = Icons.Rounded.Info,
                    iconContentDescription = stringResource(R.string.curriculum_disclaimer_title),
                    cornerRadius = 20.dp,
                    testTag = "curriculum_class_disclaimer",
                )
            }

            item {
                if (requiresAppUpdate) {
                    GlassAppUpdateRequiredCard()
                    return@item
                }
                AnimatedContent(
                    targetState = curriculumState,
                    transitionSpec = {
                        if (reduceMotion) {
                            fadeIn(snap()) togetherWith fadeOut(snap())
                        } else {
                            fadeIn() togetherWith fadeOut()
                        }
                    },
                    label = "curriculum_state_transition",
                ) { state ->
                    when (state) {
                        ScreenDataState.Loading -> GlassLoadingStateList(
                            testTag = "curriculum_loading_skeleton",
                            cardCount = 3,
                        )

                        ScreenDataState.Empty -> GlassEmptyStateCard(
                            icon = Icons.Rounded.AutoStories,
                            title = stringResource(R.string.curriculum_empty_title),
                            subtitle = stringResource(R.string.curriculum_empty_subtitle),
                            testTag = "curriculum_empty_state",
                        )

                        ScreenDataState.Error -> GlassErrorStateCard(
                            onRetry = onRetry,
                            cardTestTag = "curriculum_error_state",
                            retryTestTag = "curriculum_retry_button",
                            errorKind = dataErrorKind,
                        )

                        is ScreenDataState.Content -> {
                            val sorted = state.data.sortedBy { it.subject.lowercase(Locale.ROOT) }
                            if (sorted.isEmpty()) {
                                GlassEmptyStateCard(
                                    icon = Icons.Rounded.AutoStories,
                                    title = stringResource(R.string.curriculum_empty_title),
                                    subtitle = stringResource(R.string.curriculum_empty_subtitle),
                                    testTag = "curriculum_empty_state",
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    sorted.forEachIndexed { idx, item ->
                                        StaggeredGlassEntrance(index = idx) {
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
    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("curriculum_subject_card_$index"),
        cornerRadius = 22.dp,
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(6.dp),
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
                StatusChip(
                    text = stringResource(R.string.curriculum_no_plan_chip),
                    tone = StatusTone.NEUTRAL,
                    icon = Icons.Rounded.Info,
                    cornerRadius = 10.dp,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    textStyle = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.testTag("curriculum_no_plan_badge_$index"),
                )
            } else {
                StatusChip(
                    text = stringResource(R.string.curriculum_percent_format, item.percentDone),
                    tone = if (item.percentDone >= 100) StatusTone.SUCCESS else StatusTone.INFO,
                    icon = if (item.percentDone >= 100) Icons.Rounded.CheckCircle else Icons.Rounded.AutoStories,
                    cornerRadius = 10.dp,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    textStyle = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.testTag("curriculum_percent_badge_$index"),
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (!item.hasPlan) {
            Text(
                text = stringResource(R.string.curriculum_no_plan_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            val fraction = (item.percentDone / 100f).coerceIn(0f, 1f)
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .semantics { contentDescription = progressDesc }
                    .testTag("curriculum_progress_bar_$index"),
                color = if (item.percentDone >= 100) {
                    MaterialTheme.colorScheme.tertiary
                } else {
                    MaterialTheme.colorScheme.primary
                },
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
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
            }
        }

        val cleanNextTitle = item.nextChapterTitle.trim()
        if (cleanNextTitle.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.curriculum_next_chapter_format, cleanNextTitle),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        val formattedEndDate = ParentDisplayFormatters.formatDate(
            raw = item.nextPlannedEnd,
            isHindi = isHindi,
        ).takeIf { it.isNotBlank() && it != "—" }
        if (formattedEndDate != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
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
        cornerRadius = 18.dp,
        testTag = testTag,
    )
}
