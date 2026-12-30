package com.example.parent.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingFlat
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.example.parent.model.ChildSummary
import com.example.parent.model.ExamResult
import com.example.parent.model.ParentAnalyticsAndFocusEngine
import com.example.parent.model.ParentInstitutionMode
import com.example.parent.ui.design.DesignKeyValueRow
import com.example.parent.ui.design.DesignStatusChip
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.FormModalSheet
import com.example.parent.ui.design.InfoCard
import com.example.parent.ui.design.PrimaryButton
import com.example.parent.ui.design.SecondaryButton
import com.example.parent.ui.theme.ParentDisplayFormatters
import com.example.parent.ui.theme.StatusMessageBox
import com.example.parent.ui.theme.StatusTone
import com.example.parent.util.ParentReportPdfGenerator
import java.util.Locale
import kotlin.math.abs
import com.example.parent.model.i18n.parentUiStr

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ResultsSubjectComparisonCard(
    results: List<ExamResult>,
    isHindi: Boolean,
    modifier: Modifier = Modifier,
) {
    val progressions = remember(results, isHindi) {
        ParentAnalyticsAndFocusEngine.computeSubjectProgression(results, isHindi)
    }
    if (progressions.isEmpty()) return

    val latestTitle = parentUiStr(isHindi, results[0].examNameHi, results[0].examNameEn)
    val prevTitle = parentUiStr(isHindi, results[1].examNameHi, results[1].examNameEn)

    InfoCard(
        elevated = false,
        modifier = modifier.testTag("results_subject_comparison_card"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoGraph,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = parentUiStr(isHindi, "पिछली परीक्षा से विषय-वार तुलना", "Subject Progression Across Terms"),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 2,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xxs))
        Text(
            text = "$latestTitle vs $prevTitle",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))

        progressions.take(8).forEach { row ->
            val sign = if (row.deltaPct >= 0.0) "+" else "-"
            val roundedDelta = String.format(Locale.US, "%.1f", abs(row.deltaPct))
            val deltaText = if (abs(row.deltaPct) < 0.05) {
                parentUiStr(isHindi, "स्थिर", "Steady")
            } else {
                "$sign$roundedDelta%"
            }
            val (tone, trendIcon) = when {
                row.deltaPct >= 2.0 -> StatusTone.SUCCESS to Icons.AutoMirrored.Rounded.TrendingUp
                row.deltaPct <= -2.0 -> StatusTone.WARNING to Icons.AutoMirrored.Rounded.TrendingDown
                else -> StatusTone.NEUTRAL to Icons.AutoMirrored.Rounded.TrendingFlat
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = DesignTokens.Spacing.xxs),
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
                ) {
                    Text(
                        text = "${row.subjectLabel} · ${row.latestMarksLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                    )
                    DesignStatusChip(
                        text = deltaText,
                        tone = tone,
                        icon = trendIcon,
                    )
                }
                LinearProgressIndicator(
                    progress = { (row.latestScorePct / 100.0).toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                    color = if (row.latestScorePct >= 75.0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OfficialReportCardPreviewSheet(
    exam: ExamResult,
    selectedChild: ChildSummary?,
    institutionMode: ParentInstitutionMode,
    isHindi: Boolean,
    isDemoSession: Boolean,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var feedbackBanner by remember(exam.resultId) { mutableStateOf<Pair<StatusTone, String>?>(null) }

    val childName = selectedChild?.child?.displayName(isHindi)?.takeIf { it.isNotBlank() }
        ?: parentUiStr(isHindi, "छात्र", "Student")
    val schoolName = selectedChild?.child?.displaySchool(isHindi)?.takeIf { it.isNotBlank() }
        ?: parentUiStr(isHindi, "स्कूल व कोचिंग पोर्टल", "School Parent Portal")
    val classLabel = selectedChild?.child?.let { profile ->
        ParentDisplayFormatters.formatClassAndRoll(
            className = profile.className,
            section = profile.section,
            rollNumber = profile.rollNumber,
            isHindi = isHindi,
        )
    }.orEmpty().ifBlank { exam.termLabel.ifBlank { institutionMode.labelEn } }
    val rollNumber = selectedChild?.child?.rollNumber.orEmpty()
    val admissionNo = selectedChild?.child?.admissionNo.orEmpty()
    val attendancePct = selectedChild?.attendanceSummary?.percentage
    val examTitle = (parentUiStr(isHindi, exam.examNameHi, exam.examNameEn)).ifBlank {
        exam.examNameEn.ifBlank { exam.examNameHi }
    }
    val summaryText = remember(exam, childName, schoolName, classLabel, attendancePct, isHindi) {
        buildString {
            appendLine(institutionMode.reportCardTitle(isHindi))
            appendLine("$schoolName · $examTitle")
            appendLine("${parentUiStr(isHindi, "छात्र", "Student")}: $childName ($classLabel)")
            if (admissionNo.isNotBlank()) {
                appendLine("${parentUiStr(isHindi, "प्रवेश क्रमांक", "Admission No")}: $admissionNo")
            }
            if (attendancePct != null) {
                appendLine("${parentUiStr(isHindi, "उपस्थिति", "Attendance")}: $attendancePct%")
            }
            appendLine("${parentUiStr(isHindi, "कुल प्रतिशत", "Overall Score")}: ${ParentDisplayFormatters.safePercentage(exam.percentage)}% (${exam.grade})")
            if (exam.totalMax > 0) {
                appendLine("${parentUiStr(isHindi, "कुल अंक", "Total")}: ${ParentDisplayFormatters.formatScoreNumber(exam.totalObtained)}/${exam.totalMax}")
            }
            appendLine("---")
            exam.subjects.forEach { s ->
                val label = parentUiStr(isHindi, s.subjectHi, s.subjectEn)
                appendLine("• $label: ${ParentDisplayFormatters.formatScoreNumber(s.obtained)}/${s.maxMarks} ${s.grade}")
            }
            val remarks = parentUiStr(isHindi, exam.remarksHi, exam.remarksEn)
            if (remarks.isNotBlank()) {
                appendLine("${parentUiStr(isHindi, "टिप्पणी", "Remarks")}: $remarks")
            }
        }.trim()
    }

    FormModalSheet(
        title = institutionMode.reportCardTitle(isHindi),
        subtitle = examTitle,
        onDismissRequest = onDismiss,
        testTag = "official_report_card_sheet",
        actions = {
            PrimaryButton(
                text = stringResource(R.string.close_label),
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                testTag = "official_report_card_close_button",
            )
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm)) {
            feedbackBanner?.let { (tone, msg) ->
                StatusMessageBox(
                    tone = tone,
                    message = msg,
                    testTag = "official_report_card_feedback",
                )
            }

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("official_report_card_identity_header"),
            ) {
                Column(
                    modifier = Modifier.padding(DesignTokens.Spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Badge,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = schoolName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 2,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Text(
                        text = childName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                    )
                    Text(
                        text = classLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                        verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
                    ) {
                        if (admissionNo.isNotBlank()) {
                            DesignStatusChip(
                                text = "${parentUiStr(isHindi, "प्रवेश", "Adm")}: $admissionNo",
                                tone = StatusTone.NEUTRAL,
                            )
                        }
                        if (attendancePct != null) {
                            DesignStatusChip(
                                text = "${parentUiStr(isHindi, "उपस्थिति", "Attendance")}: $attendancePct%",
                                tone = if (attendancePct >= 75) StatusTone.SUCCESS else StatusTone.WARNING,
                            )
                        }
                        DesignStatusChip(
                            text = "${ParentDisplayFormatters.safePercentage(exam.percentage)}% ${exam.grade}".trim(),
                            tone = if (exam.passed == false) StatusTone.WARNING else StatusTone.INFO,
                        )
                    }
                }
            }

            if (isDemoSession) {
                StatusMessageBox(
                    tone = StatusTone.INFO,
                    message = parentUiStr(isHindi, "डेमो पूर्वावलोकन — लाइव स्कूल सिंक होने पर वास्तविक मुहर व अंक दिखेंगे।", "Demo preview — synced school report data appears automatically when linked."),
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (exam.subjects.isEmpty()) {
                Text(
                    text = stringResource(R.string.results_marks_unpublished_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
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

            val remarks = parentUiStr(isHindi, exam.remarksHi, exam.remarksEn)
            if (remarks.isNotBlank()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    text = stringResource(R.string.results_remarks_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = remarks,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
            ) {
                SecondaryButton(
                    text = parentUiStr(isHindi, "PDF साझा करें", "Share PDF"),
                    icon = Icons.Rounded.Description,
                    onClick = {
                        val bytes = ParentReportPdfGenerator.buildBilingualVisualExamPdfBytes(
                            context = context,
                            childName = childName,
                            schoolName = schoolName,
                            classLabel = classLabel,
                            rollNumber = rollNumber,
                            admissionNo = admissionNo,
                            attendancePct = attendancePct,
                            institutionLabel = parentUiStr(isHindi, institutionMode.labelHi, institutionMode.labelEn),
                            result = exam,
                            isHindi = isHindi,
                        )
                        val shared = ParentReportPdfGenerator.writePdfAndShare(
                            context = context,
                            fileName = "official_report_${exam.resultId.ifBlank { "card" }}.pdf",
                            pdfBytes = bytes,
                            chooserTitle = parentUiStr(isHindi, "रिपोर्ट कार्ड PDF साझा करें", "Share Official Report Card PDF"),
                            shareSubject = examTitle,
                            shareText = parentUiStr(isHindi, "छात्र का आधिकारिक प्रगति रिपोर्ट कार्ड PDF संलग्न है।", "Attached student official progress report card PDF."),
                        )
                        feedbackBanner = if (shared) {
                            StatusTone.SUCCESS to parentUiStr(isHindi, "PDF रिपोर्ट तैयार और शेयर मेनू खुल गया।", "Report PDF generated and ready to share.")
                        } else {
                            StatusTone.WARNING to parentUiStr(isHindi, "PDF साझा करने के लिए कोई समर्थित ऐप नहीं मिला।", "No PDF viewer or share handler available on this device.")
                        }
                    },
                    testTag = "official_report_pdf_button",
                )
                SecondaryButton(
                    text = parentUiStr(isHindi, "शेयर करें", "Share Text"),
                    icon = Icons.Rounded.Share,
                    onClick = {
                        val launched = runCatching {
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, examTitle)
                                putExtra(Intent.EXTRA_TEXT, summaryText)
                            }
                            context.startActivity(Intent.createChooser(intent, examTitle))
                        }.isSuccess
                        if (!launched) {
                            feedbackBanner = StatusTone.WARNING to parentUiStr(isHindi, "टेक्स्ट साझा करने में त्रुटि आई।", "Unable to open share chooser.")
                        }
                    },
                    testTag = "official_report_share_button",
                )
                SecondaryButton(
                    text = parentUiStr(isHindi, "कॉपी करें", "Copy"),
                    icon = Icons.Rounded.ContentCopy,
                    onClick = {
                        val copied = runCatching {
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                ?: return@runCatching false
                            cb.setPrimaryClip(ClipData.newPlainText("Report Card", summaryText))
                            true
                        }.getOrDefault(false)
                        feedbackBanner = if (copied) {
                            StatusTone.SUCCESS to parentUiStr(isHindi, "रिपोर्ट सारांश क्लिपबोर्ड पर कॉपी हो गया।", "Report summary copied to clipboard.")
                        } else {
                            StatusTone.WARNING to parentUiStr(isHindi, "कॉपी करने में समस्या आई।", "Could not copy summary.")
                        }
                    },
                    testTag = "official_report_copy_button",
                )
            }
        }
    }
}
