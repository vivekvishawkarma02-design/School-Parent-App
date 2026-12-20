package com.example.parent.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingFlat
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.parent.R
import com.example.parent.data.DataErrorKind
import com.example.parent.model.ExamResult
import com.example.parent.ui.design.DesignDataErrorState
import com.example.parent.ui.design.DesignKeyValueRow
import com.example.parent.ui.design.DesignLoadingSkeletonList
import com.example.parent.ui.design.DesignStatusChip
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.DesignUpdateRequiredCard
import com.example.parent.ui.design.EmptyState
import com.example.parent.ui.design.FormModalSheet
import com.example.parent.ui.design.InfoCard
import com.example.parent.ui.design.OfflineBanner
import com.example.parent.ui.design.PrimaryButton
import com.example.parent.ui.design.ScreenScaffold
import com.example.parent.ui.design.SecondaryButton
import com.example.parent.ui.state.ScreenDataState
import com.example.parent.ui.theme.AppTopHeader
import com.example.parent.ui.theme.DemoBadge
import com.example.parent.ui.theme.ParentDisplayFormatters
import com.example.parent.ui.theme.StatusTone
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ResultsScreen(
    results: List<ExamResult>,
    isHindi: Boolean,
    onResultDetailClosed: () -> Unit,
    modifier: Modifier = Modifier,
    resultsState: ScreenDataState<List<ExamResult>> =
        if (results.isEmpty()) ScreenDataState.Empty else ScreenDataState.Content(results),
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onRetry: () -> Unit = {},
    isDemoSession: Boolean = true,
    requiresAppUpdate: Boolean = false,
    dataErrorKind: DataErrorKind = DataErrorKind.GENERIC,
    onBack: (() -> Unit)? = null,
    isOffline: Boolean = false,
) {
    if (onBack != null) {
        BackHandler(onBack = onBack)
    }
    var selectedResult by remember { mutableStateOf<ExamResult?>(null) }

    ScreenScaffold(modifier = modifier) { scrollBottomPadding ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .testTag("results_pull_refresh"),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("results_list"),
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
                        title = stringResource(R.string.results_title),
                        titleStyle = MaterialTheme.typography.headlineSmall,
                        onBackClick = onBack,
                        backButtonTestTag = if (onBack != null) "results_back_button" else null,
                        showDemoBadge = isDemoSession,
                        applySystemTopInsets = true,
                        headerTestTag = "results_section_header",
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

                when (resultsState) {
                    ScreenDataState.Loading -> item(key = "loading") {
                        DesignLoadingSkeletonList(
                            testTag = "results_loading_skeleton",
                            cardCount = 3,
                        )
                    }

                    ScreenDataState.Empty -> item(key = "empty") {
                        EmptyState(
                            icon = Icons.Rounded.School,
                            title = stringResource(R.string.empty_results_title),
                            subtitle = stringResource(R.string.empty_results_subtitle),
                            testTag = "results_empty_state",
                        )
                    }

                    ScreenDataState.Error -> item(key = "error") {
                        DesignDataErrorState(
                            onRetry = onRetry,
                            cardTestTag = "results_error_state",
                            retryTestTag = "results_retry_button",
                            errorKind = dataErrorKind,
                        )
                    }

                    is ScreenDataState.Content -> {
                        val trend = ScreenViewStateMappers.computeResultsTrend(resultsState.data)
                        if (trend != null) {
                            item(key = "results_trend") {
                                ResultsTrendChip(trend = trend)
                            }
                        }
                        itemsIndexed(
                            items = resultsState.data,
                            key = { idx, exam -> "result_${exam.resultId}_$idx" },
                        ) { _, exam ->
                            ExamResultCard(
                                exam = exam,
                                isHindi = isHindi,
                                isDemoSession = isDemoSession,
                                onOpenDetail = { selectedResult = exam },
                            )
                        }
                    }
                }
            }
        }
    }

    val examToShow = selectedResult
    if (examToShow != null) {
        val closeDetail = {
            onResultDetailClosed()
            selectedResult = null
        }
        ExamResultDetailSheet(
            exam = examToShow,
            isHindi = isHindi,
            isDemoSession = isDemoSession,
            onClose = closeDetail,
        )
    }
}

@Composable
private fun ResultsTrendChip(trend: ExamTrendSummary) {
    val formattedDelta = ParentDisplayFormatters.formatScoreNumber(abs(trend.deltaPercent))
    val (label, tone, icon) = when (trend.direction) {
        ExamTrend.UP -> Triple(
            stringResource(R.string.results_trend_up_format, formattedDelta),
            StatusTone.SUCCESS,
            Icons.AutoMirrored.Rounded.TrendingUp,
        )
        ExamTrend.DOWN -> Triple(
            stringResource(R.string.results_trend_down_format, formattedDelta),
            StatusTone.DANGER,
            Icons.AutoMirrored.Rounded.TrendingDown,
        )
        ExamTrend.FLAT -> Triple(
            stringResource(R.string.results_trend_flat),
            StatusTone.NEUTRAL,
            Icons.AutoMirrored.Rounded.TrendingFlat,
        )
    }
    DesignStatusChip(
        text = label,
        tone = tone,
        icon = icon,
        testTag = "results_trend_chip",
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExamResultCard(
    exam: ExamResult,
    isHindi: Boolean,
    isDemoSession: Boolean,
    onOpenDetail: () -> Unit,
) {
    InfoCard(
        elevated = true,
        testTag = "result_card_${exam.resultId}",
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(end = DesignTokens.Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
            ) {
                Text(
                    text = if (isHindi) exam.examNameHi else exam.examNameEn,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val formattedTerm = ParentDisplayFormatters.formatTermOrDate(
                    raw = exam.termLabel,
                    isHindi = isHindi,
                )
                if (formattedTerm.isNotBlank()) {
                    Text(
                        text = formattedTerm,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
            ) {
                if (exam.grade.isNotBlank()) {
                    DesignStatusChip(
                        text = stringResource(R.string.results_grade_format, exam.grade),
                        tone = StatusTone.SUCCESS,
                    )
                }
                exam.passed?.let { isPassed ->
                    DesignStatusChip(
                        text = stringResource(
                            if (isPassed) {
                                R.string.results_status_passed
                            } else {
                                R.string.results_status_needs_improvement
                            },
                        ),
                        tone = if (isPassed) StatusTone.SUCCESS else StatusTone.DANGER,
                        testTag = "result_passed_badge_${exam.resultId}",
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))
        val scoreLine = buildString {
            append(stringResource(R.string.results_overall_score))
            append(": ")
            append(
                stringResource(
                    R.string.results_percentage_format,
                    ParentDisplayFormatters.safePercentage(exam.percentage),
                ),
            )
            if (exam.totalMax > 0) {
                append(" • ")
                append(
                    stringResource(
                        R.string.results_subject_marks_str_format,
                        ParentDisplayFormatters.formatScoreNumber(exam.totalObtained),
                        exam.totalMax,
                    ),
                )
            }
        }
        Text(
            text = scoreLine,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )

        if (exam.subjects.isNotEmpty()) {
            Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
            exam.subjects.take(3).forEach { subject ->
                val marksLabel = stringResource(
                    R.string.results_subject_marks_str_format,
                    ParentDisplayFormatters.formatScoreNumber(subject.obtained),
                    subject.maxMarks,
                )
                DesignKeyValueRow(
                    label = if (isHindi) subject.subjectHi else subject.subjectEn,
                    value = if (subject.grade.isNotBlank()) "$marksLabel (${subject.grade})" else marksLabel,
                    stackThreshold = 340.dp,
                )
            }
        } else {
            Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
            Text(
                text = stringResource(R.string.results_marks_unpublished),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("result_marks_unpublished_${exam.resultId}"),
            )
        }

        val hasMarksCardDetails = exam.subjects.isNotEmpty() ||
            exam.remarksHi.isNotBlank() ||
            exam.remarksEn.isNotBlank()
        if (isDemoSession || hasMarksCardDetails) {
            Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
            ) {
                if (isDemoSession) {
                    DemoBadge()
                }
                if (hasMarksCardDetails) {
                    SecondaryButton(
                        text = stringResource(R.string.results_open_detail),
                        onClick = onOpenDetail,
                        testTag = "open_result_button_${exam.resultId}",
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExamResultDetailSheet(
    exam: ExamResult,
    isHindi: Boolean,
    isDemoSession: Boolean,
    onClose: () -> Unit,
) {
    FormModalSheet(
        title = stringResource(R.string.results_detail_title),
        subtitle = if (isHindi) exam.examNameHi else exam.examNameEn,
        onDismissRequest = onClose,
        testTag = "result_detail_dialog",
        actions = {
            PrimaryButton(
                text = stringResource(R.string.close_label),
                onClick = onClose,
                modifier = Modifier.fillMaxWidth(),
                testTag = "result_detail_close_button",
            )
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm)) {
            if (isDemoSession) {
                DemoBadge()
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
            ) {
                DesignStatusChip(
                    text = stringResource(
                        R.string.results_detail_score_summary_format,
                        ParentDisplayFormatters.safePercentage(exam.percentage),
                    ),
                    tone = StatusTone.INFO,
                )
                if (exam.grade.isNotBlank()) {
                    DesignStatusChip(
                        text = stringResource(R.string.results_grade_format, exam.grade),
                        tone = StatusTone.SUCCESS,
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            if (exam.subjects.isEmpty()) {
                Text(
                    text = stringResource(R.string.results_marks_unpublished_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("result_detail_marks_unpublished"),
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs)) {
                    exam.subjects.forEach { subject ->
                        DesignKeyValueRow(
                            label = if (isHindi) subject.subjectHi else subject.subjectEn,
                            value = stringResource(
                                R.string.results_subject_marks_str_format,
                                ParentDisplayFormatters.formatScoreNumber(subject.obtained),
                                subject.maxMarks,
                            ),
                            supportingText = subject.grade.takeIf { it.isNotBlank() }
                                ?.let { stringResource(R.string.results_subject_grade_format, it) },
                            stackThreshold = 340.dp,
                        )
                    }
                }
            }
            val remarksText = if (isHindi) exam.remarksHi else exam.remarksEn
            if (remarksText.isNotBlank()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs)) {
                    Text(
                        text = stringResource(R.string.results_remarks_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = remarksText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}
