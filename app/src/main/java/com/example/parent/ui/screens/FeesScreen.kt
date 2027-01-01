package com.example.parent.ui.screens

import androidx.compose.material.icons.rounded.Description
import com.example.parent.util.ParentReportPdfGenerator

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.parent.R
import com.example.parent.data.DataErrorKind
import com.example.parent.data.ParentSuiteCloudSync
import com.example.parent.data.ParentSyncedSuitePolicy
import com.example.parent.model.ChildSummary
import com.example.parent.model.FeeReceipt
import com.example.parent.model.FeesSummary
import com.example.parent.ui.design.DesignDataErrorState
import com.example.parent.ui.design.DesignKeyValueRow
import com.example.parent.ui.design.DesignLoadingSkeletonList
import com.example.parent.ui.design.DesignStatusChip
import com.example.parent.ui.design.DesignStatusTimeline
import com.example.parent.ui.design.DesignStatusTimelineItem
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.DesignUpdateRequiredCard
import com.example.parent.ui.design.EmptyState
import com.example.parent.ui.design.FormModalSheet
import com.example.parent.ui.design.InfoCard
import com.example.parent.ui.design.OfflineBanner
import com.example.parent.ui.design.PrimaryButton
import com.example.parent.ui.design.ScreenScaffold
import com.example.parent.ui.design.SecondaryButton
import com.example.parent.ui.design.SectionHeader
import com.example.parent.ui.design.StatCard
import com.example.parent.ui.state.ScreenDataState
import com.example.parent.ui.theme.AppTopHeader
import com.example.parent.ui.theme.DemoBadge
import com.example.parent.ui.theme.LocalSemanticColors
import com.example.parent.ui.theme.ParentDisplayFormatters
import com.example.parent.ui.theme.StatusMessageBox
import com.example.parent.ui.theme.StatusTone
import com.example.parent.model.i18n.parentUiFmt
import com.example.parent.model.i18n.parentUiStr

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FeesScreen(
    feesSummary: FeesSummary?,
    isHindi: Boolean,
    onReceiptViewCompleted: () -> Unit,
    modifier: Modifier = Modifier,
    feesState: ScreenDataState<FeesSummary> = when {
        feesSummary == null -> ScreenDataState.Empty
        !feesSummary.hasAnyFeeData -> ScreenDataState.Empty
        else -> ScreenDataState.Content(feesSummary)
    },
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onRetry: () -> Unit = {},
    isDemoSession: Boolean = true,
    requiresAppUpdate: Boolean = false,
    dataErrorKind: DataErrorKind = DataErrorKind.GENERIC,
    isOffline: Boolean = false,
    orgId: String = "",
    selectedChild: ChildSummary? = null,
    nowMsProvider: () -> Long = System::currentTimeMillis,
) {
    val context = LocalContext.current
    var activeReceipt by remember(selectedChild?.child?.id) { mutableStateOf<FeeReceipt?>(null) }
    var feePdfShareError by remember(selectedChild?.child?.id) { mutableStateOf(false) }
    var syncedPolicy by remember(orgId) { mutableStateOf(ParentSyncedSuitePolicy()) }
    LaunchedEffect(orgId) {
        if (orgId.isNotBlank()) {
            ParentSuiteCloudSync.fetchSuitePolicy(context, orgId).onSuccess {
                syncedPolicy = it
                com.example.parent.data.ParentSuiteLocalPrefs.setSchoolDefaultUiPattern(context, it.uiPattern)
            }
        }
    }
    val semantics = LocalSemanticColors.current
    val todayIso = remember(nowMsProvider()) { ScreenViewStateMappers.todayIsoIst(nowMsProvider()) }

    ScreenScaffold(modifier = modifier) { bottomPadding ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .testTag("fees_pull_refresh"),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("fees_list"),
                contentPadding = PaddingValues(
                    start = DesignTokens.Spacing.screenMargin,
                    end = DesignTokens.Spacing.screenMargin,
                    top = DesignTokens.Spacing.sm,
                    bottom = bottomPadding,
                ),
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm),
            ) {
                item(key = "header") {
                    AppTopHeader(
                        title = stringResource(R.string.fees_title),
                        titleStyle = MaterialTheme.typography.headlineSmall,
                        showDemoBadge = isDemoSession,
                        applySystemTopInsets = true,
                        headerTestTag = "fees_section_header",
                        horizontalPadding = 0.dp,
                        topSpacingAfterInset = 0.dp,
                        bottomSpacing = 0.dp,
                    )
                }

                if (isOffline) {
                    item(key = "offline_banner") {
                        OfflineBanner(onRetry = onRefresh)
                    }
                }

                if (requiresAppUpdate) {
                    item(key = "app_update") {
                        DesignUpdateRequiredCard()
                    }
                    return@LazyColumn
                }

                when (feesState) {
                    ScreenDataState.Loading -> item(key = "loading") {
                        DesignLoadingSkeletonList(
                            testTag = "fees_loading_skeleton",
                            cardCount = 3,
                        )
                    }

                    ScreenDataState.Empty -> item(key = "empty") {
                        EmptyState(
                            icon = Icons.Rounded.AccountBalanceWallet,
                            title = stringResource(R.string.empty_fees_title),
                            subtitle = stringResource(R.string.empty_fees_subtitle),
                            testTag = "fees_empty_state",
                        )
                    }

                    ScreenDataState.Error -> item(key = "error") {
                        DesignDataErrorState(
                            onRetry = onRetry,
                            cardTestTag = "fees_error_state",
                            retryTestTag = "fees_retry_button",
                            errorKind = dataErrorKind,
                        )
                    }

                    is ScreenDataState.Content -> item(key = "fees_content") {
                        val data = feesState.data
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm),
                        ) {
                            if (!syncedPolicy.allowParentOnlineFeeGateway) {
                                StatusMessageBox(
                                    tone = StatusTone.INFO,
                                    title = stringResource(R.string.fees_pay_at_school_title),
                                    message = stringResource(R.string.fees_pay_at_school_desc),
                                    icon = Icons.Rounded.Info,
                                    iconContentDescription = stringResource(R.string.fees_pay_at_school_title),
                                    cornerRadius = DesignTokens.Radius.card,
                                    testTag = "fees_school_payment_notice",
                                )
                            } else {
                                StatusMessageBox(
                                    tone = StatusTone.INFO,
                                    title = parentUiStr(isHindi, "ऑनलाइन फ़ीस भुगतान उपलब्ध", "Online Fee Payment Available"),
                                    message = parentUiStr(isHindi, "आप नीचे UPI चेकआउट या स्कूल कार्यालय दोनों से शुल्क जमा कर सकते हैं।", "You can pay via UPI checkout below or at the school counter."),
                                    icon = Icons.Rounded.Payments,
                                    iconContentDescription = parentUiStr(isHindi, "ऑनलाइन फ़ीस भुगतान उपलब्ध", "Online Fee Payment Available"),
                                    cornerRadius = DesignTokens.Radius.card,
                                    testTag = "fees_school_payment_notice",
                                )
                            }

                            FeesSummaryStatsSection(summary = data, isHindi = isHindi)

                            val pendingFeeLabel = stringResource(R.string.fees_pending_amount)
                            val paidFeeLabel = stringResource(R.string.fees_paid_total)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                            ) {
                                SecondaryButton(
                                    text = parentUiStr(isHindi, "फीस विवरण शेयर", "Share Statement"),
                                    icon = Icons.Rounded.Share,
                                    onClick = {
                                        val statementText = buildString {
                                            appendLine(parentUiStr(isHindi, "विद्यालय शुल्क सारांश", "School Fee Statement"))
                                            appendLine("$pendingFeeLabel: ${ParentDisplayFormatters.formatRupeesFromPaise(data.effectiveDuePaise)}")
                                            if (data.hasPaidTotal) {
                                                appendLine("$paidFeeLabel: ${ParentDisplayFormatters.formatRupeesFromPaise(data.effectivePaidPaise)}")
                                            }
                                            if (data.lastReceiptNo.isNotBlank()) {
                                                appendLine("Latest Receipt: ${data.lastReceiptNo}")
                                            }
                                        }
                                        runCatching {
                                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_SUBJECT, "School Fee Statement")
                                                putExtra(Intent.EXTRA_TEXT, statementText)
                                            }
                                            context.startActivity(Intent.createChooser(sendIntent, null))
                                        }
                                    },
                                    testTag = "fees_share_statement_button",
                                )
                                SecondaryButton(
                                    text = parentUiStr(isHindi, "फीस स्टेटमेंट PDF", "Statement PDF"),
                                    icon = androidx.compose.material.icons.Icons.Rounded.Description,
                                    onClick = {
                                        val feeChildName = selectedChild?.child?.displayName(isHindi)?.takeIf { it.isNotBlank() }
                                            ?: data.childId.ifBlank { "Student" }
                                        val feeSchoolName = selectedChild?.child?.displaySchool(isHindi)?.takeIf { it.isNotBlank() }
                                            ?: "School Parent Suite"
                                        val pdfBytes = ParentReportPdfGenerator.buildFeeStatementPdfBytes(
                                            childName = feeChildName,
                                            schoolName = feeSchoolName,
                                            summary = data,
                                            currencyFormatter = ParentDisplayFormatters::formatRupeesFromPaise,
                                            context = context,
                                            isHindi = isHindi,
                                        )
                                        val shared = ParentReportPdfGenerator.writePdfAndShare(
                                            context = context,
                                            fileName = "fee_statement_${data.childId.ifBlank { "summary" }}.pdf",
                                            pdfBytes = pdfBytes,
                                            chooserTitle = parentUiStr(isHindi, "फीस स्टेटमेंट PDF साझा करें", "Share Fee Statement PDF"),
                                            shareSubject = "School Fee Statement PDF",
                                            shareText = parentUiStr(isHindi, "शुल्क स्टेटमेंट PDF संलग्न है।", "Attached school fee statement PDF."),
                                        )
                                        feePdfShareError = !shared
                                    },
                                    testTag = "fees_export_statement_pdf_button",
                                )
                            }
                            if (feePdfShareError) {
                                StatusMessageBox(
                                    tone = StatusTone.WARNING,
                                    message = parentUiStr(isHindi, "PDF साझा करने के लिए कोई ऐप उपलब्ध नहीं है।", "Could not open a PDF app to share this statement."),
                                )
                            }

                            if (data.effectiveDuePaise > 0L) {
                                val formattedDue = ParentDisplayFormatters.formatRupeesFromPaise(data.effectiveDuePaise)
                                StatusMessageBox(
                                    tone = StatusTone.WARNING,
                                    title = stringResource(R.string.fees_due_banner_title, formattedDue),
                                    message = stringResource(R.string.fees_due_banner_subtitle),
                                    icon = Icons.Rounded.WarningAmber,
                                    iconContentDescription = stringResource(R.string.fees_due_banner_title, formattedDue),
                                    cornerRadius = DesignTokens.Radius.card,
                                    testTag = "fees_due_banner",
                                )
                            }

                            if (data.pendingMonths.isNotEmpty()) {
                                InfoCard(elevated = false, testTag = "fees_pending_months_card") {
                                    Text(
                                        text = stringResource(R.string.fees_pending_months_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                                        verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                                    ) {
                                        data.pendingMonths.forEachIndexed { idx, monthTag ->
                                            DesignStatusChip(
                                                text = monthTag,
                                                tone = StatusTone.WARNING,
                                                testTag = "fees_pending_month_chip_$idx",
                                            )
                                        }
                                    }
                                }
                            }

                            if (data.lateFinePaise > 0L ||
                                data.nextInstallmentAmountPaise > 0L ||
                                data.nextInstallmentDueDate.isNotBlank() ||
                                data.policyNote.isNotBlank()
                            ) {
                                FeesPolicyInfoCard(data = data, isHindi = isHindi)
                            }

                            if (data.installments.isNotEmpty()) {
                                FeesInstallmentsTimelineCard(
                                    data = data,
                                    todayIso = todayIso,
                                    isHindi = isHindi,
                                )
                            }

                            if (data.dueItems.isNotEmpty()) {
                                InfoCard(elevated = false, testTag = "fees_due_items_card") {
                                    Text(
                                        text = stringResource(R.string.fees_due_items_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
                                    data.dueItems.forEachIndexed { idx, due ->
                                        if (idx > 0) {
                                            HorizontalDivider(modifier = Modifier.padding(vertical = DesignTokens.Spacing.xxs))
                                        }
                                        val formattedDue = ParentDisplayFormatters.formatDate(
                                            raw = due.dueDateLabel,
                                            isHindi = isHindi,
                                        ).takeIf { it.isNotBlank() && it != "—" }
                                        DesignKeyValueRow(
                                            label = due.label,
                                            supportingText = formattedDue?.let {
                                                stringResource(R.string.due_by_format, it)
                                            },
                                            value = ParentDisplayFormatters.formatRupeesFromPaise(due.amountPaise),
                                            valueColor = MaterialTheme.colorScheme.tertiary,
                                            valueFontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }

                            SectionHeader(
                                title = stringResource(R.string.fees_history_title),
                                testTag = "fees_history_header",
                            )

                            if (data.receipts.isEmpty() && data.lastReceiptNo.isNotBlank()) {
                                InfoCard(elevated = false, testTag = "fees_last_receipt_card") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm),
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(DesignTokens.Radius.button),
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            modifier = Modifier.size(44.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Rounded.ReceiptLong,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.size(22.dp),
                                                )
                                            }
                                        }
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            Text(
                                                text = stringResource(R.string.fees_last_receipt_title),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = stringResource(R.string.fees_last_receipt_number_format, data.lastReceiptNo),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            } else if (data.receipts.isEmpty()) {
                                InfoCard(elevated = false, testTag = "fees_no_receipts_card") {
                                    Text(
                                        text = stringResource(R.string.fees_no_receipts_hint),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            data.receipts.forEach { receipt ->
                                FeeReceiptCard(
                                    receipt = receipt,
                                    isHindi = isHindi,
                                    isDemoSession = isDemoSession,
                                    presentColor = semantics.present,
                                    onViewReceipt = { activeReceipt = receipt },
                                )
                            }

                            FeesMultiTemplateAndGatewayCard(
                                feesSummary = data,
                                isHindi = isHindi,
                                gatewayEnabled = syncedPolicy.allowParentOnlineFeeGateway,
                                orgId = orgId,
                                childName = selectedChild?.child?.displayName(isHindi).orEmpty(),
                                schoolName = selectedChild?.let {
                                    parentUiStr(isHindi, it.child.schoolLabelHi, it.child.schoolLabelEn)
                                }.orEmpty(),
                            )
                        }
                    }
                }
            }
        }
    }

    val receiptToShow = activeReceipt
    if (receiptToShow != null) {
        val closeReceipt: () -> Unit = {
            onReceiptViewCompleted()
            activeReceipt = null
        }
        val receiptTitle = (parentUiStr(isHindi, receiptToShow.titleHi, receiptToShow.titleEn)).trim()
        val forMonthsLabel = receiptToShow.forMonths.trim().takeIf { it.isNotEmpty() }?.let {
            "${stringResource(R.string.fees_receipt_for_months_label)}: $it"
        }
        val receiptSubtitle = listOfNotNull(
            receiptTitle.takeIf { it.isNotEmpty() },
            forMonthsLabel,
        ).joinToString(" • ").ifEmpty { null }
        var receiptCopied by remember(receiptToShow.receiptId) { mutableStateOf(false) }
        var receiptPdfShareError by remember(receiptToShow.receiptId) { mutableStateOf(false) }
        val receiptExportSummary = remember(receiptToShow, isHindi) {
            buildString {
                appendLine(parentUiFmt(isHindi, "रसीद #{0}", "Receipt #{0}", receiptToShow.receiptId))
                if (receiptTitle.isNotBlank()) appendLine(receiptTitle)
                appendLine(parentUiFmt(isHindi, "राशि: {0}", "Amount: {0}", ParentDisplayFormatters.formatRupeesFromPaise(receiptToShow.amountPaise)))
                appendLine(parentUiFmt(isHindi, "तिथि: {0}", "Date: {0}", ParentDisplayFormatters.formatDate(raw = receiptToShow.dateLabel, isHindi = isHindi)))
                val modeText = parentUiStr(isHindi, receiptToShow.paymentModeHi.ifBlank { receiptToShow.paymentModeEn }, receiptToShow.paymentModeEn.ifBlank { receiptToShow.paymentModeHi })
                if (modeText.isNotBlank()) appendLine(parentUiFmt(isHindi, "माध्यम: {0}", "Mode: {0}", modeText))
                if (forMonthsLabel != null) appendLine(forMonthsLabel)
            }.trim()
        }
        FormModalSheet(
            title = stringResource(R.string.fees_receipt_detail_title),
            subtitle = receiptSubtitle,
            onDismissRequest = closeReceipt,
            testTag = "receipt_detail_dialog",
            actions = {
                PrimaryButton(
                    text = stringResource(R.string.close_label),
                    onClick = closeReceipt,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "receipt_detail_close_button",
                )
            },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)) {
                if (receiptCopied) {
                    StatusMessageBox(
                        tone = StatusTone.SUCCESS,
                        message = parentUiStr(isHindi, "रसीद विवरण कॉपी हो गया।", "Receipt summary copied to clipboard."),
                    )
                }
                if (receiptPdfShareError) {
                    StatusMessageBox(
                        tone = StatusTone.WARNING,
                        message = parentUiStr(isHindi, "PDF साझा करने के लिए कोई ऐप उपलब्ध नहीं है।", "Could not open a PDF app to share this receipt."),
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
                ) {
                    if (isDemoSession) {
                        DemoBadge()
                    }
                    Text(
                        text = stringResource(R.string.fees_receipt_number_format, receiptToShow.receiptId),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterVertically),
                    )
                }
                HorizontalDivider()
                DesignKeyValueRow(
                    label = stringResource(R.string.fees_amount_label),
                    value = ParentDisplayFormatters.formatRupeesFromPaise(receiptToShow.amountPaise),
                    valueColor = semantics.present,
                    valueFontWeight = FontWeight.Bold,
                    stackThreshold = 220.dp,
                )
                DesignKeyValueRow(
                    label = stringResource(R.string.fees_date_label),
                    value = ParentDisplayFormatters.formatDate(
                        raw = receiptToShow.dateLabel,
                        isHindi = isHindi,
                    ),
                    stackThreshold = 220.dp,
                )
                DesignKeyValueRow(
                    label = stringResource(R.string.fees_payment_mode_label),
                    value = (parentUiStr(isHindi, receiptToShow.paymentModeHi, receiptToShow.paymentModeEn))
                        .ifBlank { "—" },
                    stackThreshold = 220.dp,
                )
                Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                ) {
                    SecondaryButton(
                        text = parentUiStr(isHindi, "कॉपी करें", "Copy Receipt"),
                        icon = Icons.Rounded.ContentCopy,
                        onClick = {
                            val copied = runCatching {
                                val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    ?: return@runCatching false
                                cb.setPrimaryClip(ClipData.newPlainText("Fee Receipt", receiptExportSummary))
                                true
                            }.getOrDefault(false)
                            if (copied) {
                                receiptCopied = true
                            }
                        },
                        testTag = "receipt_copy_button",
                    )
                    SecondaryButton(
                        text = parentUiStr(isHindi, "शेयर करें", "Share Summary"),
                        icon = Icons.Rounded.Share,
                        onClick = {
                            runCatching {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "Fee Receipt #${receiptToShow.receiptId}")
                                    putExtra(Intent.EXTRA_TEXT, receiptExportSummary)
                                }
                                context.startActivity(Intent.createChooser(intent, null))
                            }
                        },
                        testTag = "receipt_share_button",
                    )
                    SecondaryButton(
                        text = parentUiStr(isHindi, "रसीद PDF", "Receipt PDF"),
                        icon = androidx.compose.material.icons.Icons.Rounded.Description,
                        onClick = {
                            val pdfBytes = ParentReportPdfGenerator.buildFeeReceiptPdfBytes(
                                childName = selectedChild?.child?.displayName(isHindi)?.ifBlank { "Student" } ?: "Student",
                                schoolName = selectedChild?.let {
                                    (parentUiStr(isHindi, it.child.schoolLabelHi, it.child.schoolLabelEn)).ifBlank { "School Parent Suite" }
                                } ?: "School Parent Suite",
                                receipt = receiptToShow,
                                currencyFormatter = ParentDisplayFormatters::formatRupeesFromPaise,
                                context = context,
                                isHindi = isHindi,
                            )
                            val shared = ParentReportPdfGenerator.writePdfAndShare(
                                context = context,
                                fileName = "fee_receipt_${receiptToShow.receiptId.ifBlank { "slip" }}.pdf",
                                pdfBytes = pdfBytes,
                                chooserTitle = parentUiStr(isHindi, "रसीद PDF साझा करें", "Share Fee Receipt PDF"),
                                shareSubject = "Fee Receipt #${receiptToShow.receiptId}",
                                shareText = parentUiStr(isHindi, "विद्यालय शुल्क रसीद PDF संलग्न है।", "Attached official fee receipt PDF."),
                            )
                            receiptPdfShareError = !shared
                        },
                        testTag = "receipt_export_pdf_button",
                    )
                }
            }
        }
    }
}

