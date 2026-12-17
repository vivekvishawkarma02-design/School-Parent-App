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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.parent.R
import com.example.parent.data.DataErrorKind
import com.example.parent.model.ExamResult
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
) {
    if (onBack != null) {
        BackHandler(onBack = onBack)
    }
    var selectedResult by remember { mutableStateOf<ExamResult?>(null) }
    val reduceMotion = LocalReduceMotion.current
    val scrollBottomPadding = rememberScrollBottomPadding()

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier
            .fillMaxSize()
            .systemHorizontalCutoutPaddingIfNotConsumed()
            .systemBottomInsetPaddingIfNotConsumed()
            .testTag("results_pull_refresh"),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("results_list"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = scrollBottomPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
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

            item {
                if (requiresAppUpdate) {
                    GlassAppUpdateRequiredCard()
                    return@item
                }
                AnimatedContent(
                    targetState = resultsState,
                    transitionSpec = {
                        if (reduceMotion) {
                            fadeIn(snap()) togetherWith fadeOut(snap())
                        } else {
                            fadeIn() togetherWith fadeOut()
                        }
                    },
                    label = "results_state_transition",
                ) { state ->
                    when (state) {
                        ScreenDataState.Loading -> GlassLoadingStateList(
                            testTag = "results_loading_skeleton",
                            cardCount = 3,
                        )

                        ScreenDataState.Empty -> GlassEmptyStateCard(
                            icon = Icons.Rounded.School,
                            title = stringResource(R.string.empty_results_title),
                            subtitle = stringResource(R.string.empty_results_subtitle),
                            testTag = "results_empty_state",
                        )

                        ScreenDataState.Error -> GlassErrorStateCard(
                            onRetry = onRetry,
                            cardTestTag = "results_error_state",
                            retryTestTag = "results_retry_button",
                            errorKind = dataErrorKind,
                        )

                        is ScreenDataState.Content -> {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                state.data.forEachIndexed { index, exam ->
                                    StaggeredGlassEntrance(index = index) {
                                        LiquidGlassCard(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("result_card_${exam.resultId}"),
                                            elevated = true,
                                            cornerRadius = 24.dp,
                                        ) {
                                            FlowRow(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Column(
                                                    modifier = Modifier
                                                        .weight(1f, fill = false)
                                                        .padding(end = 8.dp),
                                                    verticalArrangement = Arrangement.spacedBy(3.dp),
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
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                                ) {
                                                    if (exam.grade.isNotBlank()) {
                                                        StatusChip(
                                                            text = stringResource(
                                                                R.string.results_grade_format,
                                                                exam.grade,
                                                            ),
                                                            tone = StatusTone.SUCCESS,
                                                            cornerRadius = 14.dp,
                                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                            textStyle = MaterialTheme.typography.labelLarge,
                                                            fontWeight = FontWeight.Bold,
                                                        )
                                                    }
                                                    exam.passed?.let { isPassed ->
                                                        StatusChip(
                                                            text = stringResource(
                                                                if (isPassed) {
                                                                    R.string.results_status_passed
                                                                } else {
                                                                    R.string.results_status_needs_improvement
                                                                },
                                                            ),
                                                            tone = if (isPassed) StatusTone.SUCCESS else StatusTone.DANGER,
                                                            cornerRadius = 14.dp,
                                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                            textStyle = MaterialTheme.typography.labelLarge,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.testTag("result_passed_badge_${exam.resultId}"),
                                                        )
                                                    }
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(10.dp))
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
                                                Spacer(modifier = Modifier.height(10.dp))
                                                exam.subjects.take(3).forEach { subject ->
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(vertical = 3.dp),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        Text(
                                                            text = if (isHindi) subject.subjectHi else subject.subjectEn,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .padding(end = 8.dp),
                                                        )
                                                        val marksLabel = stringResource(
                                                            R.string.results_subject_marks_str_format,
                                                            ParentDisplayFormatters.formatScoreNumber(subject.obtained),
                                                            subject.maxMarks,
                                                        )
                                                        Text(
                                                            text = if (subject.grade.isNotBlank()) {
                                                                "$marksLabel (${subject.grade})"
                                                            } else {
                                                                marksLabel
                                                            },
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                        )
                                                    }
                                                }
                                            } else {
                                                Spacer(modifier = Modifier.height(8.dp))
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
                                                Spacer(modifier = Modifier.height(12.dp))
                                                FlowRow(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                                ) {
                                                    if (isDemoSession) {
                                                        DemoBadge()
                                                    }
                                                    if (hasMarksCardDetails) {
                                                        OutlinedButton(
                                                            onClick = { selectedResult = exam },
                                                            shape = RoundedCornerShape(14.dp),
                                                            modifier = Modifier
                                                                .minimumInteractiveComponentSize()
                                                                .testTag("open_result_button_${exam.resultId}"),
                                                        ) {
                                                            Text(text = stringResource(R.string.results_open_detail))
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
    }

    val examToShow = selectedResult
    if (examToShow != null) {
        Dialog(
            onDismissRequest = {
                selectedResult = null
                onResultDetailClosed()
            },
            properties = DialogProperties(decorFitsSystemWindows = true),
        ) {
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("result_detail_dialog"),
                elevated = true,
                cornerRadius = 26.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.results_detail_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                        )
                        if (isDemoSession) {
                            DemoBadge()
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (isHindi) examToShow.examNameHi else examToShow.examNameEn,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        StatusChip(
                            text = stringResource(
                                R.string.results_detail_score_summary_format,
                                ParentDisplayFormatters.safePercentage(examToShow.percentage),
                            ),
                            tone = StatusTone.INFO,
                            cornerRadius = 10.dp,
                        )
                        if (examToShow.grade.isNotBlank()) {
                            StatusChip(
                                text = stringResource(R.string.results_grade_format, examToShow.grade),
                                tone = StatusTone.SUCCESS,
                                cornerRadius = 10.dp,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(10.dp))

                    if (examToShow.subjects.isEmpty()) {
                        Text(
                            text = stringResource(R.string.results_marks_unpublished_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("result_detail_marks_unpublished"),
                        )
                    } else {
                        examToShow.subjects.forEach { subject ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp),
                                ) {
                                    Text(
                                        text = if (isHindi) subject.subjectHi else subject.subjectEn,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    if (subject.grade.isNotBlank()) {
                                        Text(
                                            text = stringResource(R.string.results_subject_grade_format, subject.grade),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Text(
                                    text = stringResource(
                                        R.string.results_subject_marks_str_format,
                                        ParentDisplayFormatters.formatScoreNumber(subject.obtained),
                                        subject.maxMarks,
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }

                    val remarksText = if (isHindi) examToShow.remarksHi else examToShow.remarksEn
                    if (remarksText.isNotBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(10.dp))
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
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = {
                            selectedResult = null
                            onResultDetailClosed()
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("result_detail_close_button"),
                    ) {
                        Text(text = stringResource(R.string.close_label))
                    }
                }
            }
        }
    }
}
