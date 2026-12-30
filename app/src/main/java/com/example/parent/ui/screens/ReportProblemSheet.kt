package com.example.parent.ui.screens

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.example.parent.BuildConfig
import com.example.parent.R
import com.example.parent.bus.ParentBusConfig
import com.example.parent.data.LegalSupportConfig
import com.example.parent.diagnostics.MaskedErrorEntry
import com.example.parent.diagnostics.SupportReportBuilder
import com.example.parent.diagnostics.SupportReportInput
import com.example.parent.model.i18n.parentUiStr
import com.example.parent.ui.design.AppTextButton
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.FormField
import com.example.parent.ui.design.FormModalSheet
import com.example.parent.ui.design.InfoCard
import com.example.parent.ui.design.PrimaryButton
import com.example.parent.ui.design.SecondaryButton
import com.example.parent.ui.state.ParentUiState
import com.example.parent.ui.theme.StatusMessageBox
import com.example.parent.ui.theme.StatusTone

internal fun buildSupportReportInput(
    uiState: ParentUiState,
    busConfig: ParentBusConfig,
    lastSyncAtMs: Long,
    nowMs: Long,
    entries: List<MaskedErrorEntry>,
): SupportReportInput = SupportReportInput(
    versionName = BuildConfig.VERSION_NAME,
    versionCode = BuildConfig.VERSION_CODE,
    buildType = BuildConfig.BUILD_TYPE,
    androidSdk = Build.VERSION.SDK_INT,
    deviceModel = Build.MODEL.orEmpty().ifBlank { "unknown" },
    language = uiState.language.code,
    theme = uiState.themeMode.name.lowercase(),
    appLockEnabled = uiState.appLock.isEnabled,
    isOnline = uiState.isOnline,
    linkedChildrenCount = uiState.children.size,
    dataSourceMode = if (uiState.isUsingFirestore) "LIVE" else "DEMO",
    busLiveFlagEnabled = busConfig.busLiveEnabledParent,
    busContractV11FlagEnabled = busConfig.busContractV11EnabledParent,
    lastSyncAtMs = lastSyncAtMs,
    nowMs = nowMs,
    entries = entries,
)

internal fun copySupportReportToClipboard(
    context: Context,
    label: String,
    reportText: String,
): Boolean = runCatching {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        ?: return false
    clipboard.setPrimaryClip(ClipData.newPlainText(label, reportText))
    true
}.getOrDefault(false)

internal fun shareSupportReport(
    context: Context,
    subject: String,
    reportText: String,
    supportEmail: String,
): Boolean {
    val safeEmail = LegalSupportConfig.sanitizeSupportEmail(supportEmail)
    val needsNewTask = context !is Activity
    if (safeEmail.isNotBlank()) {
        val mailIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).apply {
            putExtra(Intent.EXTRA_EMAIL, arrayOf(safeEmail))
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, reportText)
            if (needsNewTask) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launchedMail = try {
            context.startActivity(mailIntent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
        if (launchedMail) return true
    }

    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        if (safeEmail.isNotBlank()) {
            putExtra(Intent.EXTRA_EMAIL, arrayOf(safeEmail))
        }
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, reportText)
        if (needsNewTask) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return try {
        context.startActivity(sendIntent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}

/**
 * User-initiated problem report modal sheet backed by [FormModalSheet] and [SupportReportBuilder].
 * Never sends data over the network itself; shares strictly via clipboard, mailto, or Android share.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportProblemSheet(
    baseInput: SupportReportInput,
    supportEmail: String,
    onClearDiagnostics: () -> Unit,
    onShowSuccess: (String) -> Unit,
    onShowInfo: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onCopyOverride: ((String) -> Boolean)? = null,
    onShareOverride: ((String) -> Boolean)? = null,
) {
    val context = LocalContext.current
    var selectedCategory by rememberSaveable { mutableStateOf("General Feedback") }
    var noteText by rememberSaveable { mutableStateOf("") }
    val previewText = remember(baseInput, selectedCategory, noteText) {
        val taggedNote = if (noteText.isBlank()) {
            "[$selectedCategory]"
        } else {
            "[$selectedCategory] $noteText"
        }
        SupportReportBuilder.build(baseInput.copy(optionalNote = taggedNote))
    }

    val titleText = stringResource(R.string.report_problem_title)
    val shareSubject = stringResource(R.string.report_problem_share_subject)
    val copiedFeedback = stringResource(R.string.report_problem_copied_feedback)
    val shareFallbackFeedback = stringResource(R.string.report_problem_share_fallback_feedback)
    val clearedFeedback = stringResource(R.string.report_problem_cleared_feedback)

    fun performCopy(text: String) {
        if (onCopyOverride != null) {
            onCopyOverride(text)
        } else {
            copySupportReportToClipboard(context, titleText, text)
        }
    }

    FormModalSheet(
        title = titleText,
        subtitle = stringResource(R.string.report_problem_subtitle),
        onDismissRequest = onDismiss,
        testTag = "report_problem_sheet",
        modifier = modifier,
        actions = {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(
                    space = DesignTokens.Touch.buttonGap,
                    alignment = Alignment.End,
                ),
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
            ) {
                SecondaryButton(
                    text = stringResource(R.string.report_problem_copy_button),
                    icon = Icons.Rounded.ContentCopy,
                    onClick = {
                        performCopy(previewText)
                        onShowSuccess(copiedFeedback)
                    },
                    testTag = "report_problem_copy_button",
                )
                PrimaryButton(
                    text = stringResource(R.string.report_problem_share_button),
                    icon = Icons.Rounded.Share,
                    onClick = {
                        val shared = if (onShareOverride != null) {
                            onShareOverride(previewText)
                        } else {
                            shareSupportReport(
                                context = context,
                                subject = shareSubject,
                                reportText = previewText,
                                supportEmail = supportEmail,
                            )
                        }
                        if (shared) {
                            onDismiss()
                        } else {
                            performCopy(previewText)
                            onShowInfo(shareFallbackFeedback)
                        }
                    },
                    testTag = "report_problem_share_button",
                )
            }
        },
    ) {
        StatusMessageBox(
            tone = StatusTone.INFO,
            message = stringResource(R.string.report_problem_privacy_note),
            icon = Icons.Rounded.VerifiedUser,
            iconContentDescription = null,
            cornerRadius = DesignTokens.Radius.card,
            testTag = "report_problem_privacy_banner",
        )

        Spacer(modifier = Modifier.height(DesignTokens.Spacing.md))

        val activeCode = com.example.parent.model.ParentRegionalLanguageRegistry.activeLanguageCode.value
        val isHindi = activeCode == "hi" || baseInput.language.equals("hi", ignoreCase = true)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
        ) {
            listOf(
                "Crash / Bug" to parentUiStr(isHindi, "क्रैश / बग", "Crash / Bug"),
                "Login / Link Code" to parentUiStr(isHindi, "लॉगिन / लिंक कोड", "Login / Link Code"),
                "Bus GPS" to parentUiStr(isHindi, "बस GPS", "Bus GPS"),
                "Sync / Display" to parentUiStr(isHindi, "सिंक / डिस्प्ले", "Sync / Display"),
            ).forEach { (key, label) ->
                FilterChip(
                    selected = selectedCategory == key,
                    onClick = { selectedCategory = key },
                    label = { Text(label, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.minimumInteractiveComponentSize(),
                )
            }
        }

        Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))

        FormField(
            value = noteText,
            onValueChange = { updated ->
                noteText = updated.take(SupportReportBuilder.MAX_NOTE_LENGTH)
            },
            label = stringResource(R.string.report_problem_note_label),
            placeholder = stringResource(R.string.report_problem_note_hint),
            helperText = stringResource(
                R.string.report_problem_note_counter,
                noteText.length,
                SupportReportBuilder.MAX_NOTE_LENGTH,
            ),
            singleLine = false,
            testTag = "report_problem_note_input",
            supportingTextTestTag = "report_problem_note_counter",
        )

        Spacer(modifier = Modifier.height(DesignTokens.Spacing.md))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
        ) {
            Column(
                modifier = Modifier.weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
            ) {
                Text(
                    text = stringResource(R.string.report_problem_preview_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.report_problem_preview_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            AppTextButton(
                text = stringResource(R.string.report_problem_clear_button),
                contentColor = MaterialTheme.colorScheme.error,
                onClick = {
                    onClearDiagnostics()
                    onShowInfo(clearedFeedback)
                },
                testTag = "report_problem_clear_button",
            )
        }

        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))

        InfoCard(
            elevated = false,
            testTag = "report_problem_preview_card",
        ) {
            Text(
                text = previewText,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("report_problem_preview_text"),
            )
        }
    }
}
