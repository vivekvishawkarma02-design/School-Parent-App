package com.example.parent.ui.screens

import android.content.Intent
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import com.example.parent.data.ParentSuiteLocalPrefs
import com.example.parent.model.ExamResult
import com.example.parent.model.FocusTimerPreset
import com.example.parent.model.ParentAnalyticsAndFocusEngine
import com.example.parent.ui.design.DesignStatusChip
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.FormModalSheet
import com.example.parent.ui.design.InfoCard
import com.example.parent.ui.design.PrimaryButton
import com.example.parent.ui.design.SecondaryButton
import com.example.parent.ui.theme.StatusTone
import java.util.Locale
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ResultsSubjectInsightsCard(
    results: List<ExamResult>,
    isHindi: Boolean,
    modifier: Modifier = Modifier,
) {
    val insight = remember(results, isHindi) {
        ParentAnalyticsAndFocusEngine.computeAcademicInsight(results, isHindi)
    } ?: return
    val context = LocalContext.current
    val shareText = remember(insight, results.size, isHindi) {
        ParentAnalyticsAndFocusEngine.buildShareableInsightText(insight, results.size, isHindi)
    }

    InfoCard(
        elevated = false,
        modifier = modifier.testTag("results_subject_insights_card"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = if (isHindi) "विषय-वार विश्लेषण व सुझाव" else "Subject Insights & Focus Radar",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
        ) {
            insight.strongestSubject?.let { strong ->
                DesignStatusChip(
                    text = if (isHindi) {
                        "मज़बूत: ${strong.subjectLabel} (${String.format(Locale.US, "%.0f", strong.averagePercentage)}%)"
                    } else {
                        "Strongest: ${strong.subjectLabel} (${String.format(Locale.US, "%.0f", strong.averagePercentage)}%)"
                    },
                    tone = StatusTone.SUCCESS,
                    testTag = "results_strongest_subject_chip",
                )
            }
            insight.focusSubject?.let { weak ->
                DesignStatusChip(
                    text = if (isHindi) {
                        "अभ्यास योग्य: ${weak.subjectLabel} (${String.format(Locale.US, "%.0f", weak.averagePercentage)}%)"
                    } else {
                        "Focus: ${weak.subjectLabel} (${String.format(Locale.US, "%.0f", weak.averagePercentage)}%)"
                    },
                    tone = StatusTone.WARNING,
                    testTag = "results_focus_subject_chip",
                )
            }
            insight.improvementDelta?.let { delta ->
                val sign = if (delta >= 0.0) "+" else ""
                DesignStatusChip(
                    text = "${if (isHindi) "प्रवृत्ति" else "Trend"}: $sign${String.format(Locale.US, "%.1f", delta)}%",
                    tone = if (delta >= 0.0) StatusTone.SUCCESS else StatusTone.WARNING,
                )
            }
        }

        if (insight.subjectBreakdown.isNotEmpty()) {
            Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
            ) {
                insight.subjectBreakdown.take(6).forEach { sub ->
                    DesignStatusChip(
                        text = "${sub.subjectLabel} ${String.format(Locale.US, "%.0f", sub.averagePercentage)}%",
                        tone = if (sub.averagePercentage >= 75.0) StatusTone.INFO else StatusTone.NEUTRAL,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
        SecondaryButton(
            text = if (isHindi) "विश्लेषण शेयर करें" else "Share Subject Insight",
            icon = Icons.Rounded.Share,
            onClick = {
                runCatching {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Subject Insight Summary")
                        putExtra(Intent.EXTRA_TEXT, shareText)
                    }
                    context.startActivity(Intent.createChooser(intent, null))
                }
            },
            modifier = Modifier.fillMaxWidth(),
            testTag = "results_share_insight_button",
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudyFocusTimerAndFlashcardsCard(
    isHindi: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showSheet by remember { mutableStateOf(false) }
    var completedSessions by remember {
        mutableIntStateOf(ParentSuiteLocalPrefs.getFocusSessionsCompleted(context))
    }

    InfoCard(
        elevated = false,
        modifier = modifier.testTag("learning_study_focus_card"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
        ) {
            Icon(
                imageVector = Icons.Rounded.Timer,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isHindi) "अध्ययन टाइमर व फ़्लैशकार्ड" else "Study Focus Timer & Flashcards",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (isHindi) {
                        "ऑफ़लाइन पोमोडोरो टाइमर व परीक्षा पुनरावृत्ति कार्ड · पूरे सत्र: $completedSessions"
                    } else {
                        "Offline Pomodoro study timer & quick flip revision cards · Completed: $completedSessions"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
        SecondaryButton(
            text = if (isHindi) "टाइमर व कार्ड खोलें" else "Open Timer & Flashcards",
            icon = Icons.Rounded.Style,
            onClick = { showSheet = true },
            modifier = Modifier.fillMaxWidth(),
            testTag = "learning_open_focus_sheet_button",
        )
    }

    if (showSheet) {
        StudyFocusModalSheet(
            isHindi = isHindi,
            onSessionCompleted = {
                completedSessions = ParentSuiteLocalPrefs.incrementFocusSessionsCompleted(context)
            },
            completedSessions = completedSessions,
            onDismiss = { showSheet = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudyFocusModalSheet(
    isHindi: Boolean,
    completedSessions: Int,
    onSessionCompleted: () -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedPreset by rememberSaveable { mutableStateOf(FocusTimerPreset.POMODORO_25) }
    var remainingSeconds by rememberSaveable { mutableIntStateOf(selectedPreset.minutes * 60) }
    var isRunning by rememberSaveable { mutableStateOf(false) }

    val flashcards = ParentAnalyticsAndFocusEngine.defaultFlashcards
    var cardIndex by remember { mutableIntStateOf(0) }
    var showAnswer by remember { mutableStateOf(false) }

    LaunchedEffect(isRunning) {
        while (isRunning && remainingSeconds > 0) {
            delay(1000L)
            remainingSeconds -= 1
            if (remainingSeconds <= 0) {
                isRunning = false
                onSessionCompleted()
            }
        }
    }

    FormModalSheet(
        title = if (isHindi) "अध्ययन टाइमर व फ़्लैशकार्ड" else "Focus Timer & Revision Cards",
        subtitle = if (isHindi) "पूर्ण सत्र: $completedSessions" else "Completed sessions: $completedSessions",
        onDismissRequest = {
            isRunning = false
            onDismiss()
        },
        testTag = "study_focus_modal_sheet",
        actions = {
            SecondaryButton(
                text = if (isHindi) "बंद करें" else "Close",
                onClick = {
                    isRunning = false
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
            )
        },
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
        ) {
            FocusTimerPreset.entries.forEach { preset ->
                FilterChip(
                    selected = selectedPreset == preset,
                    onClick = {
                        isRunning = false
                        selectedPreset = preset
                        remainingSeconds = preset.minutes * 60
                    },
                    label = { Text(if (isHindi) preset.labelHi else preset.labelEn) },
                    modifier = Modifier.minimumInteractiveComponentSize(),
                )
            }
        }

        Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))

        InfoCard(elevated = false) {
            Text(
                text = ParentAnalyticsAndFocusEngine.formatCountdownMmSs(remainingSeconds),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("study_focus_countdown_text"),
            )
            Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
            ) {
                PrimaryButton(
                    text = when {
                        isRunning -> if (isHindi) "रोकें" else "Pause"
                        remainingSeconds == 0 -> if (isHindi) "पुनः शुरू" else "Restart"
                        else -> if (isHindi) "शुरू करें" else "Start"
                    },
                    icon = Icons.Rounded.PlayArrow,
                    onClick = {
                        if (remainingSeconds == 0) {
                            remainingSeconds = selectedPreset.minutes * 60
                        }
                        isRunning = !isRunning
                    },
                    testTag = "study_focus_start_pause_button",
                )
                SecondaryButton(
                    text = if (isHindi) "रीसेट" else "Reset",
                    icon = Icons.Rounded.Refresh,
                    onClick = {
                        isRunning = false
                        remainingSeconds = selectedPreset.minutes * 60
                    },
                )
            }
        }

        Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))
        HorizontalDivider()
        Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))

        val card = flashcards[cardIndex % flashcards.size]
        Text(
            text = if (isHindi) {
                "त्वरित फ़्लैशकार्ड (${cardIndex + 1}/${flashcards.size}) · ${card.subject}"
            } else {
                "Revision Flashcard (${cardIndex + 1}/${flashcards.size}) · ${card.subject}"
            },
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = if (showAnswer) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showAnswer = !showAnswer }
                .testTag("study_flashcard_surface"),
        ) {
            Column(
                modifier = Modifier.padding(DesignTokens.Spacing.md),
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
            ) {
                DesignStatusChip(
                    text = if (showAnswer) {
                        if (isHindi) "उत्तर" else "Answer"
                    } else {
                        if (isHindi) "प्रश्न (उत्तर देखने के लिए टैप करें)" else "Question (Tap to reveal)"
                    },
                    tone = if (showAnswer) StatusTone.SUCCESS else StatusTone.INFO,
                )
                Text(
                    text = if (showAnswer) {
                        if (isHindi) card.answerHi else card.answerEn
                    } else {
                        if (isHindi) card.questionHi else card.questionEn
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
        SecondaryButton(
            text = if (isHindi) "अगला कार्ड" else "Next Card",
            onClick = {
                cardIndex = (cardIndex + 1) % flashcards.size
                showAnswer = false
            },
            modifier = Modifier.fillMaxWidth(),
            testTag = "study_flashcard_next_button",
        )
    }
}
