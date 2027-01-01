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

