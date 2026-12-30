package com.example.parent.ui.screens

import androidx.compose.material.icons.rounded.Description
import com.example.parent.util.ParentReportPdfGenerator

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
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
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.parent.ui.theme.StatusMessageBox
import com.example.parent.R
import com.example.parent.data.DataErrorKind
import com.example.parent.data.ParentSuiteLocalPrefs
import com.example.parent.model.ChildSummary
import com.example.parent.model.ExamResult
import com.example.parent.model.ParentInstitutionMode
import com.example.parent.model.ParentInstitutionModeResolver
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
import com.example.parent.model.i18n.parentUiStr
import com.example.parent.model.i18n.parentUiFmt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ResultsScreen(
    results: List<ExamResult>,
    isHindi: Boolean,
    onResultDetailClosed: () -> Unit,
    modifier: Modifier = Modifier,
    selectedChild: ChildSummary? = null,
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
    val screenContext = LocalContext.current
    val modeOverride by ParentSuiteLocalPrefs.rememberInstitutionModeOverride(screenContext)
    val institutionMode = remember(modeOverride, selectedChild) {
        ParentInstitutionModeResolver.resolve(modeOverride, listOfNotNull(selectedChild))
    }
    var selectedResult by remember(selectedChild?.child?.id) { mutableStateOf<ExamResult?>(null) }
    var officialReportExam by remember(selectedChild?.child?.id) { mutableStateOf<ExamResult?>(null) }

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
                        subtitle = if (institutionMode != ParentInstitutionMode.SCHOOL) {
                            institutionMode.resultsHeading(isHindi)
                        } else {
                            null
                        },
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
                        if (resultsState.data.isNotEmpty()) {
                            item(key = "results_academic_summary") {
                                val summaryContext = LocalContext.current
                                var exportFeedback by remember { mutableStateOf<Pair<StatusTone, String>?>(null) }
                                val realChildName = selectedChild?.child?.displayName(isHindi)?.takeIf { it.isNotBlank() }
                                    ?: parentUiStr(isHindi, "छात्र", "Student")
                                val realSchoolName = selectedChild?.child?.displaySchool(isHindi)?.takeIf { it.isNotBlank() }
                                    ?: "School Parent Suite"
                                val realClassLabel = selectedChild?.child?.let { p ->
                                    ParentDisplayFormatters.formatClassAndRoll(p.className, p.section, p.rollNumber, isHindi)
                                }?.takeIf { it.isNotBlank() } ?: "Academic Record"
                                val validPercents = resultsState.data.mapNotNull {
                                    it.percentage.takeIf { p -> p.isFinite() && p >= 0.0 }
                                }
                                val avgLabel = if (validPercents.isNotEmpty()) {
                                    "${(validPercents.sum() / validPercents.size).toInt().coerceIn(0, 100)}%"
                                } else {
                                    "—"
                                }
                                val bestLabel = if (validPercents.isNotEmpty()) {
                                    "${validPercents.max().toInt().coerceIn(0, 100)}%"
                                } else {
                                    "—"
                                }
                                val fullProgressReportText = remember(resultsState.data, avgLabel, bestLabel, realChildName, realSchoolName, realClassLabel, isHindi) {
                                    buildString {
                                        appendLine(institutionMode.reportCardTitle(isHindi))
                                        appendLine("$realSchoolName · $realChildName ($realClassLabel)")
                                        appendLine("${parentUiStr(isHindi, "औसत", "Average")}: $avgLabel | ${parentUiStr(isHindi, "सर्वश्रेष्ठ", "Highest")}: $bestLabel | ${parentUiFmt(isHindi, "{0} परीक्षाएँ", "{0} Exams", resultsState.data.size)}")
                                        appendLine("---")
                                        resultsState.data.forEach { ex ->
                                            val title = parentUiStr(isHindi, ex.examNameHi, ex.examNameEn)
                                            val pct = ParentDisplayFormatters.safePercentage(ex.percentage)
                                            val marks = if (ex.totalMax > 0) " (${ParentDisplayFormatters.formatScoreNumber(ex.totalObtained)}/${ex.totalMax})" else ""
                                            appendLine("• $title: $pct%$marks ${ex.grade}")
                                        }
                                    }.trim()
                                }
                                InfoCard(
                                    elevated = false,
                                    testTag = "results_academic_overview_card",
                                ) {
                                    Text(
                                        text = parentUiStr(isHindi, "शैक्षणिक प्रदर्शन सारांश", "Academic Performance Overview"),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                                        verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                                    ) {
                                        DesignStatusChip(
                                            text = parentUiFmt(isHindi, "औसत: {0}", "Average: {0}", avgLabel),
                                            tone = StatusTone.INFO,
                                        )
                                        DesignStatusChip(
                                            text = parentUiFmt(isHindi, "सर्वश्रेष्ठ: {0}", "Highest: {0}", bestLabel),
                                            tone = StatusTone.SUCCESS,
                                        )
                                        DesignStatusChip(
                                            text = parentUiFmt(isHindi, "{0} परीक्षाएँ", "{0} Exams", resultsState.data.size),
                                            tone = StatusTone.NEUTRAL,
                                        )
                                        if (trend != null) {
                                            ResultsTrendChip(trend = trend)
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                                        verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                                    ) {
                                        SecondaryButton(
                                            text = parentUiStr(isHindi, "रिपोर्ट शेयर", "Share Report"),
                                            icon = Icons.Rounded.Share,
                                            onClick = {
                                                val ok = runCatching {
                                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                                        type = "text/plain"
                                                        putExtra(Intent.EXTRA_SUBJECT, parentUiStr(isHindi, "प्रगति रिपोर्ट", "Progress Report Summary"))
                                                        putExtra(Intent.EXTRA_TEXT, fullProgressReportText)
                                                    }
                                                    summaryContext.startActivity(Intent.createChooser(intent, null))
                                                }.isSuccess
                                                if (!ok) {
                                                    exportFeedback = StatusTone.WARNING to parentUiStr(isHindi, "साझा करने में त्रुटि आई।", "Could not open share dialog.")
                                                }
                                            },
                                            testTag = "results_share_full_report_button",
                                        )
                                        SecondaryButton(
                                            text = parentUiStr(isHindi, "रिपोर्ट PDF", "Export PDF"),
                                            icon = Icons.Rounded.Description,
                                            onClick = {
                                                val pdfBytes = ParentReportPdfGenerator.buildAllResultsPdfBytes(
                                                    childName = realChildName,
                                                    schoolName = realSchoolName,
                                                    classLabel = realClassLabel,
                                                    results = resultsState.data,
                                                    rollNumber = selectedChild?.child?.rollNumber.orEmpty(),
                                                    admissionNo = selectedChild?.child?.admissionNo.orEmpty(),
                                                    attendancePct = selectedChild?.attendanceSummary?.percentage,
                                                    reportHeading = institutionMode.reportCardTitle(isHindi),
                                                    context = summaryContext,
                                                    isHindi = isHindi,
                                                )
                                                val shared = ParentReportPdfGenerator.writePdfAndShare(
                                                    context = summaryContext,
                                                    fileName = "progress_report_all.pdf",
                                                    pdfBytes = pdfBytes,
                                                    chooserTitle = parentUiStr(isHindi, "प्रगति रिपोर्ट PDF साझा करें", "Share Progress Report PDF"),
                                                    shareSubject = parentUiStr(isHindi, "प्रगति रिपोर्ट PDF", "Academic Progress Report PDF"),
                                                    shareText = parentUiStr(isHindi, "छात्र का प्रगति रिपोर्ट कार्ड PDF संलग्न है।", "Attached student progress report PDF."),
                                                )
                                                exportFeedback = if (shared) {
                                                    StatusTone.SUCCESS to parentUiStr(isHindi, "PDF रिपोर्ट तैयार हो गई।", "Progress report PDF ready.")
                                                } else {
                                                    StatusTone.WARNING to parentUiStr(isHindi, "PDF साझा करने का कोई ऐप उपलब्ध नहीं है।", "No PDF viewer available to open report.")
                                                }
                                            },
                                            testTag = "results_export_pdf_button",
                                        )
                                        SecondaryButton(
                                            text = parentUiStr(isHindi, "सारांश कॉपी", "Copy All"),
                                            icon = Icons.Rounded.ContentCopy,
                                            onClick = {
                                                val copied = runCatching {
                                                    val cb = summaryContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                        ?: return@runCatching false
                                                    cb.setPrimaryClip(ClipData.newPlainText("Progress Report", fullProgressReportText))
                                                    true
                                                }.getOrDefault(false)
                                                exportFeedback = if (copied) {
                                                    StatusTone.SUCCESS to parentUiStr(isHindi, "संपूर्ण प्रगति रिपोर्ट कॉपी हो गई।", "Full progress report copied.")
                                                } else {
                                                    StatusTone.WARNING to parentUiStr(isHindi, "कॉपी करने में समस्या आई।", "Could not copy summary.")
                                                }
                                            },
                                            testTag = "results_copy_full_report_button",
                                        )
                                    }
                                    exportFeedback?.let { (tone, msg) ->
                                        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xxs))
                                        StatusMessageBox(tone = tone, message = msg)
                                    }
                                }
                            }
                        }
                        itemsIndexed(
                            items = resultsState.data,
                            key = { idx, exam -> "result_${exam.resultId}_$idx" },
                        ) { idx, exam ->
                            ExamResultCard(
                                exam = exam,
                                isHindi = isHindi,
                                isDemoSession = isDemoSession,
                                isFirstCard = idx == 0,
                                onOpenDetail = { selectedResult = exam },
                                onOpenOfficialCard = { officialReportExam = exam },
                            )
                        }
                        if (resultsState.data.isNotEmpty()) {
                            item(key = "results_subject_comparison") {
                                ResultsSubjectComparisonCard(
                                    results = resultsState.data,
                                    isHindi = isHindi,
                                )
                            }
                            item(key = "results_subject_insights") {
                                ResultsSubjectInsightsCard(
                                    results = resultsState.data,
                                    isHindi = isHindi,
                                )
                            }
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
            selectedChild = selectedChild,
            institutionMode = institutionMode,
            isHindi = isHindi,
            isDemoSession = isDemoSession,
            onOpenOfficialCard = {
                selectedResult = null
                officialReportExam = examToShow
            },
            onClose = closeDetail,
        )
    }

    val officialToShow = officialReportExam
    if (officialToShow != null) {
        OfficialReportCardPreviewSheet(
            exam = officialToShow,
            selectedChild = selectedChild,
            institutionMode = institutionMode,
            isHindi = isHindi,
            isDemoSession = isDemoSession,
            onDismiss = { officialReportExam = null },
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
    isFirstCard: Boolean,
    onOpenDetail: () -> Unit,
    onOpenOfficialCard: () -> Unit,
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
                    text = parentUiStr(isHindi, exam.examNameHi, exam.examNameEn),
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
                    label = parentUiStr(isHindi, subject.subjectHi, subject.subjectEn),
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
        if (isDemoSession || hasMarksCardDetails || exam.percentage.isFinite()) {
            Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
            ) {
                if (isDemoSession) {
                    DemoBadge()
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                ) {
                    if (hasMarksCardDetails) {
                        SecondaryButton(
                            text = stringResource(R.string.results_open_detail),
                            onClick = onOpenDetail,
                            testTag = "open_result_button_${exam.resultId}",
                        )
                    }
                    SecondaryButton(
                        text = parentUiStr(isHindi, "रिपोर्ट कार्ड", "Report Card"),
                        icon = Icons.Rounded.School,
                        onClick = onOpenOfficialCard,
                        testTag = if (isFirstCard) "results_official_card_button" else "results_official_card_button_${exam.resultId}",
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
    selectedChild: ChildSummary?,
    institutionMode: ParentInstitutionMode,
    isHindi: Boolean,
    isDemoSession: Boolean,
    onOpenOfficialCard: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    var copiedNotice by remember { mutableStateOf(false) }
    var detailPdfShareError by remember { mutableStateOf(false) }
    val realChildName = selectedChild?.child?.displayName(isHindi)?.takeIf { it.isNotBlank() } ?: "Student"
    val realSchoolName = selectedChild?.child?.displaySchool(isHindi)?.takeIf { it.isNotBlank() } ?: "School Parent Suite"
    val realClassLabel = selectedChild?.child?.let { p ->
        ParentDisplayFormatters.formatClassAndRoll(p.className, p.section, p.rollNumber, isHindi)
    }?.takeIf { it.isNotBlank() } ?: exam.termLabel.ifBlank { "Term" }
    val summaryExportText = remember(exam, realChildName, realSchoolName, realClassLabel, isHindi) {
        buildString {
            appendLine("$realSchoolName · $realChildName ($realClassLabel)")
            appendLine(parentUiStr(isHindi, exam.examNameHi, exam.examNameEn))
            appendLine("${ParentDisplayFormatters.safePercentage(exam.percentage)}% ${exam.grade}")
            exam.subjects.forEach { s ->
                val label = parentUiStr(isHindi, s.subjectHi, s.subjectEn)
                appendLine("• $label: ${ParentDisplayFormatters.formatScoreNumber(s.obtained)}/${s.maxMarks} ${s.grade}")
            }
            val remarks = parentUiStr(isHindi, exam.remarksHi, exam.remarksEn)
            if (remarks.isNotBlank()) appendLine(remarks)
        }.trim()
    }
    FormModalSheet(
        title = stringResource(R.string.results_detail_title),
        subtitle = parentUiStr(isHindi, exam.examNameHi, exam.examNameEn),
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
            if (copiedNotice) {
                StatusMessageBox(
                    tone = StatusTone.SUCCESS,
                    message = parentUiStr(isHindi, "रिपोर्ट सारांश क्लिपबोर्ड पर कॉपी हो गया।", "Report summary copied to clipboard."),
                )
            }
            if (detailPdfShareError) {
                StatusMessageBox(
                    tone = StatusTone.WARNING,
                    message = parentUiStr(isHindi, "PDF साझा करने के लिए कोई ऐप उपलब्ध नहीं है।", "Could not open a PDF app to share this report."),
                )
            }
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
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
            ) {
                SecondaryButton(
                    text = parentUiStr(isHindi, "आधिकारिक कार्ड", "Official Card"),
                    icon = Icons.Rounded.School,
                    onClick = onOpenOfficialCard,
                    testTag = "result_detail_official_card_button",
                )
                SecondaryButton(
                    text = parentUiStr(isHindi, "रिपोर्ट कॉपी", "Copy Summary"),
                    icon = Icons.Rounded.ContentCopy,
                    onClick = {
                        val copied = runCatching {
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                ?: return@runCatching false
                            cb.setPrimaryClip(ClipData.newPlainText("Report Summary", summaryExportText))
                            true
                        }.getOrDefault(false)
                        if (copied) {
                            copiedNotice = true
                        }
                    },
                    testTag = "result_copy_summary_button",
                )
                SecondaryButton(
                    text = parentUiStr(isHindi, "शेयर", "Share"),
                    icon = Icons.Rounded.Share,
                    onClick = {
                        runCatching {
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, parentUiStr(isHindi, exam.examNameHi, exam.examNameEn))
                                putExtra(Intent.EXTRA_TEXT, summaryExportText)
                            }
                            context.startActivity(Intent.createChooser(intent, parentUiStr(isHindi, exam.examNameHi, exam.examNameEn)))
                        }
                    },
                    testTag = "result_share_summary_button",
                )
                SecondaryButton(
                    text = parentUiStr(isHindi, "PDF साझा करें", "Share PDF"),
                    icon = Icons.Rounded.Description,
                    onClick = {
                        val pdfBytes = ParentReportPdfGenerator.buildBilingualVisualExamPdfBytes(
                            context = context,
                            childName = realChildName,
                            schoolName = realSchoolName,
                            classLabel = realClassLabel,
                            rollNumber = selectedChild?.child?.rollNumber.orEmpty(),
                            admissionNo = selectedChild?.child?.admissionNo.orEmpty(),
                            attendancePct = selectedChild?.attendanceSummary?.percentage,
                            institutionLabel = parentUiStr(isHindi, institutionMode.labelHi, institutionMode.labelEn),
                            result = exam,
                            isHindi = isHindi,
                        )
                        val shared = ParentReportPdfGenerator.writePdfAndShare(
                            context = context,
                            fileName = "exam_report_${exam.resultId.ifBlank { "card" }}.pdf",
                            pdfBytes = pdfBytes,
                            chooserTitle = parentUiStr(isHindi, "रिपोर्ट कार्ड PDF साझा करें", "Share Report Card PDF"),
                            shareSubject = exam.examNameEn.ifBlank { "Progress Report PDF" },
                            shareText = parentUiStr(isHindi, "परीक्षा रिपोर्ट कार्ड PDF संलग्न है।", "Attached official exam report card PDF."),
                        )
                        detailPdfShareError = !shared
                    },
                    testTag = "result_detail_pdf_button",
                )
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
                Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)) {
                    exam.subjects.forEach { subject ->
                        val ratio = if (subject.maxMarks > 0 && subject.obtained.isFinite()) {
                            (subject.obtained / subject.maxMarks.toDouble()).toFloat().coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        DesignKeyValueRow(
                            label = parentUiStr(isHindi, subject.subjectHi, subject.subjectEn),
                            value = stringResource(
                                R.string.results_subject_marks_str_format,
                                ParentDisplayFormatters.formatScoreNumber(subject.obtained),
                                subject.maxMarks,
                            ),
                            supportingText = subject.grade.takeIf { it.isNotBlank() }
                                ?.let { stringResource(R.string.results_subject_grade_format, it) },
                            stackThreshold = 340.dp,
                        )
                        LinearProgressIndicator(
                            progress = { ratio },
                            modifier = Modifier.fillMaxWidth(),
                            color = if (ratio >= 0.75f) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        )
                    }
                }
            }
            val remarksText = parentUiStr(isHindi, exam.remarksHi, exam.remarksEn)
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
