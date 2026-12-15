package com.example.parent.ui.screens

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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FactCheck
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.parent.R
import com.example.parent.ads.AdDiagnosticsRegistry
import com.example.parent.ads.AdDiagnosticsSnapshot
import com.example.parent.data.AppCheckRuntimeStatus
import com.example.parent.data.LinkCodeValidator
import com.example.parent.data.SchoolLookupDiagnosticSnapshot
import com.example.parent.data.SchoolLookupDiagnosticsStore
import com.example.parent.diagnostics.LinkCheckMasking
import com.example.parent.diagnostics.LinkCheckReport
import com.example.parent.diagnostics.LinkCheckStepId
import com.example.parent.diagnostics.LinkCheckStepStatus
import com.example.parent.model.RichFieldsPresence
import com.example.parent.ui.theme.AppTopHeader
import com.example.parent.ui.theme.LiquidGlassCard
import com.example.parent.ui.theme.LogoLoadingInline
import com.example.parent.ui.theme.StatusChip
import com.example.parent.ui.theme.StatusMessageBox
import com.example.parent.ui.theme.StatusTone
import com.example.parent.ui.theme.rememberScrollBottomPadding
import com.example.parent.ui.theme.systemBottomInsetPaddingIfNotConsumed
import com.example.parent.ui.theme.systemHorizontalCutoutPaddingIfNotConsumed
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LinkCheckScreen(
    uid: String?,
    isDemoUser: Boolean,
    isOnline: Boolean,
    isUsingFirestore: Boolean,
    selectedChildDocumentPath: String?,
    onRunDiagnostics: suspend (optionalLinkCode: String) -> LinkCheckReport,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onCopyFeedback: () -> Unit = {},
    onShareReport: ((String) -> Unit)? = null,
    isDemoSession: Boolean = true,
    selectedChildRichFields: RichFieldsPresence? = null,
    schoolLookupDiagnostic: SchoolLookupDiagnosticSnapshot = SchoolLookupDiagnosticsStore.current(),
    adDiagnostics: AdDiagnosticsSnapshot? = null,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollBottomPadding = rememberScrollBottomPadding()

    var optionalCodeInput by rememberSaveable { mutableStateOf("") }
    var isRunning by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf<LinkCheckReport?>(null) }
    val liveAdDiagnostics by AdDiagnosticsRegistry.snapshot.collectAsStateWithLifecycle()
    val effectiveAdDiagnostics = adDiagnostics ?: liveAdDiagnostics
    val busDiagnostics by com.example.parent.bus.BusDiagnosticsStore.snapshot.collectAsStateWithLifecycle()

    fun triggerRun(codeToCheck: String) {
        if (isRunning) return
        scope.launch {
            isRunning = true
            try {
                report = onRunDiagnostics(codeToCheck)
            } finally {
                isRunning = false
            }
        }
    }

    LaunchedEffect(Unit) {
        isRunning = true
        try {
            report = onRunDiagnostics(optionalCodeInput)
        } finally {
            isRunning = false
        }
    }

    val maskedUidLabel = when {
        isDemoUser -> "demo"
        uid.isNullOrBlank() -> "none"
        else -> LinkCheckMasking.maskToken(uid)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .systemHorizontalCutoutPaddingIfNotConsumed()
            .systemBottomInsetPaddingIfNotConsumed()
            .testTag("link_check_list"),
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
                title = stringResource(R.string.link_check_title),
                titleStyle = MaterialTheme.typography.titleLarge,
                onBackClick = onBack,
                backButtonTestTag = "link_check_back_button",
                showDemoBadge = isDemoSession,
                applySystemTopInsets = true,
                headerTestTag = "link_check_header",
                horizontalPadding = 0.dp,
                topSpacingAfterInset = 0.dp,
                bottomSpacing = 0.dp,
            )
        }

        item {
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("link_check_controls_card"),
                elevated = true,
                cornerRadius = 24.dp,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.FactCheck,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = stringResource(R.string.link_check_intro),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StatusChip(
                        text = "UID: $maskedUidLabel",
                        tone = if (!isDemoUser && !uid.isNullOrBlank()) StatusTone.INFO else StatusTone.WARNING,
                        cornerRadius = 10.dp,
                    )
                    StatusChip(
                        text = if (isOnline) "Online" else "Offline",
                        tone = if (isOnline) StatusTone.SUCCESS else StatusTone.DANGER,
                        cornerRadius = 10.dp,
                    )
                    StatusChip(
                        text = if (isUsingFirestore) "Firestore" else "Demo",
                        tone = if (isUsingFirestore) StatusTone.INFO else StatusTone.NEUTRAL,
                        cornerRadius = 10.dp,
                    )
                    report?.appCheckStatus?.let { appCheck ->
                        val chipTone = when (appCheck.status) {
                            AppCheckRuntimeStatus.ON -> StatusTone.SUCCESS
                            AppCheckRuntimeStatus.OFF -> StatusTone.NEUTRAL
                            AppCheckRuntimeStatus.ERROR -> StatusTone.WARNING
                        }
                        StatusChip(
                            text = stringResource(
                                R.string.link_check_app_check_chip_format,
                                appCheck.status.name,
                            ),
                            tone = chipTone,
                            cornerRadius = 10.dp,
                            modifier = Modifier.testTag("link_check_app_check_chip"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = optionalCodeInput,
                    onValueChange = { raw ->
                        optionalCodeInput = LinkCodeValidator.normalizeInput(raw)
                    },
                    label = { Text(stringResource(R.string.link_check_optional_code_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("link_check_code_input"),
                )

                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = { triggerRun(optionalCodeInput) },
                    enabled = !isRunning,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("link_check_run_button"),
                ) {
                    if (isRunning) {
                        LogoLoadingInline(
                            size = 18.dp,
                            ringColor = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = stringResource(R.string.link_check_running_label))
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(
                                if (report == null) R.string.link_check_run_button else R.string.link_check_rerun_button,
                            ),
                        )
                    }
                }
            }
        }

        item {
            val noneLabel = stringResource(R.string.link_check_value_none)
            val codeText = schoolLookupDiagnostic.schoolCodeEntered.ifBlank { noneLabel }
            val tailText = schoolLookupDiagnostic.orgIdTail.ifBlank { noneLabel }
            val errText = schoolLookupDiagnostic.lastErrorCode.ifBlank { noneLabel }
            val resultTone = when (schoolLookupDiagnostic.lookupResultLabel) {
                "FOUND", "CONFIRMED", "CONFIRMED_SAVED", "LINKED", "DEMO_FOUND", "DEMO_LINKED" -> StatusTone.SUCCESS
                "NOT_FOUND", "PERMISSION_DENIED", "ERROR", "INVALID_FORMAT" -> StatusTone.DANGER
                "OFFLINE" -> StatusTone.WARNING
                else -> StatusTone.NEUTRAL
            }
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("link_check_school_lookup_card"),
                cornerRadius = 20.dp,
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.link_check_school_lookup_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    StatusChip(
                        text = schoolLookupDiagnostic.lookupResultLabel,
                        tone = resultTone,
                        cornerRadius = 10.dp,
                        modifier = Modifier.testTag("link_check_school_result_chip"),
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${stringResource(R.string.link_check_school_code_entered)}: $codeText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("link_check_school_code_text"),
                )
                Text(
                    text = "${stringResource(R.string.link_check_school_org_tail)}: $tailText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("link_check_school_org_tail_text"),
                )
                Text(
                    text = "${stringResource(R.string.link_check_school_result)}: ${schoolLookupDiagnostic.lookupResultLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("link_check_school_result_text"),
                )
                Text(
                    text = "${stringResource(R.string.link_check_school_last_error)}: $errText",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (schoolLookupDiagnostic.lastErrorCode.isNotBlank()) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.testTag("link_check_school_last_error_text"),
                )
            }
        }

        item {
            val noneLabel = stringResource(R.string.link_check_value_none)
            val neverLabel = stringResource(R.string.link_check_ads_never)
            val rcEnabledText = if (effectiveAdDiagnostics.adsEnabledRemoteConfig) {
                stringResource(R.string.link_check_ads_enabled_yes)
            } else {
                stringResource(R.string.link_check_ads_enabled_no)
            }
            val lastIntIst = if (effectiveAdDiagnostics.lastInterstitialShownAtMs > 0L) {
                effectiveAdDiagnostics.formatTimestampIst(effectiveAdDiagnostics.lastInterstitialShownAtMs)
            } else {
                neverLabel
            }
            val lastStartupIst = if (effectiveAdDiagnostics.lastStartupShownAtMs > 0L) {
                effectiveAdDiagnostics.formatTimestampIst(effectiveAdDiagnostics.lastStartupShownAtMs)
            } else {
                neverLabel
            }
            val lastAdErr = effectiveAdDiagnostics.lastAdErrorCode?.takeIf { it.isNotBlank() } ?: noneLabel
            val idModeText = if (effectiveAdDiagnostics.isTestIdMode) {
                stringResource(R.string.link_check_ads_id_mode_test)
            } else {
                stringResource(R.string.link_check_ads_id_mode_real)
            }
            val adsTone = when {
                !effectiveAdDiagnostics.adsEnabledRemoteConfig ||
                    !effectiveAdDiagnostics.adsDisabledReason.isNullOrBlank() -> StatusTone.WARNING
                effectiveAdDiagnostics.canRequestAds -> StatusTone.SUCCESS
                else -> StatusTone.NEUTRAL
            }
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("link_check_ads_card"),
                cornerRadius = 20.dp,
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.link_check_ads_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    StatusChip(
                        text = rcEnabledText,
                        tone = adsTone,
                        cornerRadius = 10.dp,
                        modifier = Modifier.testTag("link_check_ads_status_chip"),
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${stringResource(R.string.link_check_ads_rc_enabled)}: $rcEnabledText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("link_check_ads_rc_text"),
                )
                Text(
                    text = "${stringResource(R.string.link_check_ads_consent_status)}: ${effectiveAdDiagnostics.consentStatusLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("link_check_ads_consent_text"),
                )
                Text(
                    text = "${stringResource(R.string.link_check_ads_last_interstitial)}: $lastIntIst",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("link_check_ads_last_interstitial_text"),
                )
                Text(
                    text = "${stringResource(R.string.link_check_ads_last_startup)}: $lastStartupIst",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("link_check_ads_last_startup_text"),
                )
                Text(
                    text = "${stringResource(R.string.link_check_ads_last_error)}: $lastAdErr",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (!effectiveAdDiagnostics.lastAdErrorCode.isNullOrBlank()) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.testTag("link_check_ads_last_error_text"),
                )
                Text(
                    text = "${stringResource(R.string.link_check_ads_id_mode)}: $idModeText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("link_check_ads_id_mode_text"),
                )
            }
        }

        item {
            val noneLabel = stringResource(R.string.link_check_value_none)
            val busTone = when {
                busDiagnostics.errorCodes.isNotEmpty() -> StatusTone.WARNING
                busDiagnostics.featureEnabled -> StatusTone.SUCCESS
                else -> StatusTone.NEUTRAL
            }
            val updAgeText = busDiagnostics.updateAgeSec?.let { "${it}s" } ?: "n/a"
            val routeAgeText = busDiagnostics.routeCacheAgeSec?.let { "${it}s" } ?: "n/a"
            val errCodesText = if (busDiagnostics.errorCodes.isEmpty()) {
                noneLabel
            } else {
                busDiagnostics.errorCodes.map { it.code }.sorted().joinToString(", ")
            }
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("link_check_bus_card"),
                cornerRadius = 20.dp,
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.link_check_bus_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    StatusChip(
                        text = busDiagnostics.liveStateName,
                        tone = busTone,
                        cornerRadius = 10.dp,
                        modifier = Modifier.testTag("link_check_bus_state_chip"),
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${stringResource(R.string.link_check_bus_flag)}: ${busDiagnostics.featureEnabled}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("link_check_bus_flag_text"),
                )
                Text(
                    text = "${stringResource(R.string.link_check_bus_keys)}: *${busDiagnostics.childKeyTail} / *${busDiagnostics.busKeyTail}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("link_check_bus_keys_text"),
                )
                Text(
                    text = "${stringResource(R.string.link_check_bus_ages)}: $updAgeText / $routeAgeText (${busDiagnostics.routeCacheOrigin.name})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("link_check_bus_ages_text"),
                )
                Text(
                    text = "${stringResource(R.string.link_check_bus_shift_stop)}: ${busDiagnostics.activeShift.wireValue} / resolved=${busDiagnostics.childStopResolved}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("link_check_bus_shift_text"),
                )
                Text(
                    text = "${stringResource(R.string.link_check_bus_listener)}: active=${busDiagnostics.listenerActive} / ${busDiagnostics.listenMinutesUsed}m",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("link_check_bus_listener_text"),
                )
                Text(
                    text = "${stringResource(R.string.link_check_bus_errors)}: $errCodesText",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (busDiagnostics.errorCodes.isNotEmpty()) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.testTag("link_check_bus_errors_text"),
                )
            }
        }

        val currentReport = report
        if (currentReport != null) {
            item {
                val summaryTone = when {
                    currentReport.failedCount > 0 -> StatusTone.DANGER
                    currentReport.steps.any { it.status == LinkCheckStepStatus.WARN } -> StatusTone.WARNING
                    else -> StatusTone.SUCCESS
                }
                StatusChip(
                    text = stringResource(
                        R.string.link_check_summary_format,
                        currentReport.passedCount,
                        currentReport.steps.size,
                        currentReport.readsUsed,
                        currentReport.maxReads,
                    ),
                    tone = summaryTone,
                    cornerRadius = 12.dp,
                    modifier = Modifier.testTag("link_check_summary_chip"),
                )
            }

            val failure = currentReport.firstFailure
            if (failure != null) {
                item {
                    val failureBody = buildString {
                        append(stringResource(R.string.link_check_op_label))
                        append(": ")
                        appendLine(failure.operation)
                        append(stringResource(R.string.link_check_path_label))
                        append(": ")
                        appendLine(failure.maskedPath)
                        append(stringResource(R.string.link_check_code_label))
                        append(": ")
                        appendLine(failure.exceptionCode)
                        append(stringResource(R.string.link_check_hint_label))
                        append(": ")
                        append(failure.fixHint)
                    }
                    StatusMessageBox(
                        tone = if (currentReport.failedCount > 0) StatusTone.DANGER else StatusTone.WARNING,
                        title = stringResource(R.string.link_check_failure_card_title),
                        message = failureBody,
                        icon = Icons.Rounded.ErrorOutline,
                        cornerRadius = 22.dp,
                        testTag = "link_check_failure_box",
                    )
                }
            }

            items(currentReport.steps, key = { it.id.name }) { step ->
                val stepTitleRes = when (step.id) {
                    LinkCheckStepId.AUTH_UID -> R.string.link_check_step_auth
                    LinkCheckStepId.REMOTE_CONFIG -> R.string.link_check_step_config
                    LinkCheckStepId.CHILD_SUMMARIES_QUERY -> R.string.link_check_step_query
                    LinkCheckStepId.SELECTED_CHILD_DOC -> R.string.link_check_step_child_doc
                    LinkCheckStepId.LINK_CODE_LOOKUP -> R.string.link_check_step_code_lookup
                    LinkCheckStepId.APP_CHECK -> R.string.link_check_step_app_check
                }
                val (statusTone, statusLabelRes, statusIcon) = when (step.status) {
                    LinkCheckStepStatus.PASS -> Triple(
                        StatusTone.SUCCESS,
                        R.string.link_check_status_pass,
                        Icons.Rounded.CheckCircle,
                    )
                    LinkCheckStepStatus.WARN -> Triple(
                        StatusTone.WARNING,
                        R.string.link_check_status_warn,
                        Icons.Rounded.WarningAmber,
                    )
                    LinkCheckStepStatus.FAIL -> Triple(
                        StatusTone.DANGER,
                        R.string.link_check_status_fail,
                        Icons.Rounded.ErrorOutline,
                    )
                    LinkCheckStepStatus.SKIPPED -> Triple(
                        StatusTone.NEUTRAL,
                        R.string.link_check_status_skipped,
                        null,
                    )
                }
                LiquidGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("link_check_step_${step.id.name}"),
                    cornerRadius = 20.dp,
                ) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(stepTitleRes),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .padding(end = 8.dp),
                        )
                        StatusChip(
                            text = stringResource(statusLabelRes),
                            tone = statusTone,
                            icon = statusIcon,
                            cornerRadius = 10.dp,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = step.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    step.failure?.let { detail ->
                        Spacer(modifier = Modifier.height(8.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${detail.maskedPath} • ${detail.exceptionCode}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item {
                val effectiveRich = currentReport.richFields ?: selectedChildRichFields
                val prefixLabel = stringResource(R.string.link_check_rich_fields_prefix)
                val summaryText = effectiveRich?.toSummaryLine()?.takeIf { it != "none" }
                    ?: stringResource(R.string.link_check_rich_fields_none)
                LiquidGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("link_check_rich_fields_card"),
                    cornerRadius = 20.dp,
                ) {
                    Text(
                        text = stringResource(R.string.link_check_rich_fields_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "$prefixLabel: $summaryText",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("link_check_rich_fields_text"),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    val curriculumPresent = (effectiveRich?.curriculumCount ?: 0) > 0
                    val libraryPresent = (effectiveRich?.libraryOpenCount ?: -1) >= 0
                    val warningsCount = effectiveRich?.parseWarningsCount ?: 0
                    val indicators = buildList {
                        add(Triple("attendance31", effectiveRich?.attendance31 == true, "link_check_rich_chip_attendance31"))
                        add(Triple("receipts10", effectiveRich?.receipts10 == true, "link_check_rich_chip_receipts10"))
                        add(Triple("installments", effectiveRich?.installments == true, "link_check_rich_chip_installments"))
                        add(Triple("subjects", effectiveRich?.subjects == true, "link_check_rich_chip_subjects"))
                        add(Triple("homework kind", effectiveRich?.homeworkKind == true, "link_check_rich_chip_homework_kind"))
                        add(Triple("pinned", effectiveRich?.pinned == true, "link_check_rich_chip_pinned"))
                        add(Triple("publishedAt", effectiveRich?.publishedAt == true, "link_check_rich_chip_publishedAt"))
                        add(
                            Triple(
                                if (curriculumPresent) "curriculum (${effectiveRich?.curriculumCount ?: 0})" else "curriculum",
                                curriculumPresent,
                                "link_check_rich_chip_curriculum",
                            ),
                        )
                        add(
                            Triple(
                                if (libraryPresent) "library (open ${effectiveRich?.libraryOpenCount ?: 0})" else "library",
                                libraryPresent,
                                "link_check_rich_chip_library",
                            ),
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        indicators.forEach { (label, present, chipTag) ->
                            StatusChip(
                                text = label,
                                tone = if (present) StatusTone.SUCCESS else StatusTone.NEUTRAL,
                                cornerRadius = 10.dp,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 3.dp),
                                textStyle = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.testTag(chipTag),
                            )
                        }
                        if (warningsCount > 0) {
                            StatusChip(
                                text = "warnings: $warningsCount",
                                tone = StatusTone.WARNING,
                                cornerRadius = 10.dp,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 3.dp),
                                textStyle = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.testTag("link_check_rich_chip_warnings"),
                            )
                        }
                    }
                }
            }

            item {
                val shareableText = currentReport.toShareableReport()
                val shareSubject = stringResource(R.string.link_check_title)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                clipboard?.setPrimaryClip(ClipData.newPlainText(shareSubject, shareableText))
                            }
                            onCopyFeedback()
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .minimumInteractiveComponentSize()
                            .testTag("link_check_copy_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.link_check_copy_button))
                    }

                    OutlinedButton(
                        onClick = {
                            if (onShareReport != null) {
                                onShareReport(shareableText)
                            } else {
                                runCatching {
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, shareSubject)
                                        putExtra(Intent.EXTRA_TEXT, shareableText)
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, shareSubject))
                                }
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .minimumInteractiveComponentSize()
                            .testTag("link_check_share_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.link_check_share_button))
                    }
                }
            }
        }
    }
}
