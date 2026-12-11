package com.example.parent.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.parent.R
import com.example.parent.data.DataErrorKind
import com.example.parent.model.FeeReceipt
import com.example.parent.model.FeesSummary
import com.example.parent.ui.state.ScreenDataState
import com.example.parent.ui.theme.AppTopHeader
import com.example.parent.ui.theme.DemoBadge
import com.example.parent.ui.theme.GlassAppUpdateRequiredCard
import com.example.parent.ui.theme.GlassEmptyStateCard
import com.example.parent.ui.theme.GlassErrorStateCard
import com.example.parent.ui.theme.GlassLoadingStateList
import com.example.parent.ui.theme.LiquidGlassCard
import com.example.parent.ui.theme.LocalReduceMotion
import com.example.parent.ui.theme.LocalSemanticColors
import com.example.parent.ui.theme.ParentDisplayFormatters
import com.example.parent.ui.theme.StaggeredGlassEntrance
import com.example.parent.ui.theme.StatusChip
import com.example.parent.ui.theme.StatusMessageBox
import com.example.parent.ui.theme.StatusTone
import com.example.parent.ui.theme.rememberScrollBottomPadding
import com.example.parent.ui.theme.systemBottomInsetPaddingIfNotConsumed
import com.example.parent.ui.theme.systemHorizontalCutoutPaddingIfNotConsumed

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
) {
    var activeReceipt by remember { mutableStateOf<FeeReceipt?>(null) }
    val reduceMotion = LocalReduceMotion.current
    val semantics = LocalSemanticColors.current
    val bottomPadding = rememberScrollBottomPadding()

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier
            .fillMaxSize()
            .systemHorizontalCutoutPaddingIfNotConsumed()
            .systemBottomInsetPaddingIfNotConsumed()
            .testTag("fees_pull_refresh"),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("fees_list"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = bottomPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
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

            // Offline school counter notice — no online payment gateway
            item {
                StatusMessageBox(
                    tone = StatusTone.INFO,
                    title = stringResource(R.string.fees_pay_at_school_title),
                    message = stringResource(R.string.fees_pay_at_school_desc),
                    icon = Icons.Rounded.Info,
                    iconContentDescription = stringResource(R.string.fees_pay_at_school_title),
                    cornerRadius = 24.dp,
                    testTag = "fees_school_payment_notice",
                )
            }

            item {
                if (requiresAppUpdate) {
                    GlassAppUpdateRequiredCard()
                    return@item
                }
                AnimatedContent(
                    targetState = feesState,
                    transitionSpec = {
                        if (reduceMotion) {
                            fadeIn(snap()) togetherWith fadeOut(snap())
                        } else {
                            fadeIn() togetherWith fadeOut()
                        }
                    },
                    label = "fees_state_transition",
                ) { state ->
                    when (state) {
                        ScreenDataState.Loading -> GlassLoadingStateList(
                            testTag = "fees_loading_skeleton",
                            cardCount = 3,
                        )

                        ScreenDataState.Empty -> GlassEmptyStateCard(
                            icon = Icons.Rounded.AccountBalanceWallet,
                            title = stringResource(R.string.empty_fees_title),
                            subtitle = stringResource(R.string.empty_fees_subtitle),
                            testTag = "fees_empty_state",
                        )

                        ScreenDataState.Error -> GlassErrorStateCard(
                            onRetry = onRetry,
                            cardTestTag = "fees_error_state",
                            retryTestTag = "fees_retry_button",
                            errorKind = dataErrorKind,
                        )

                        is ScreenDataState.Content -> {
                            val data = state.data
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                if (!data.hasPaidTotal) {
                                    PendingFeesCard(
                                        summary = data,
                                        isHindi = isHindi,
                                        presentColor = semantics.present,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                } else {
                                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                        val stackVertically = maxWidth < 340.dp
                                        if (stackVertically) {
                                            Column(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                            ) {
                                                PendingFeesCard(
                                                    summary = data,
                                                    isHindi = isHindi,
                                                    presentColor = semantics.present,
                                                    modifier = Modifier.fillMaxWidth(),
                                                )
                                                PaidFeesCard(
                                                    summary = data,
                                                    presentColor = semantics.present,
                                                    modifier = Modifier.fillMaxWidth(),
                                                )
                                            }
                                        } else {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            ) {
                                                PendingFeesCard(
                                                    summary = data,
                                                    isHindi = isHindi,
                                                    presentColor = semantics.present,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                PaidFeesCard(
                                                    summary = data,
                                                    presentColor = semantics.present,
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                        }
                                    }
                                }

                                if (data.pendingMonths.isNotEmpty()) {
                                    LiquidGlassCard(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("fees_pending_months_card"),
                                        cornerRadius = 24.dp,
                                    ) {
                                        Text(
                                            text = stringResource(R.string.fees_pending_months_title),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            data.pendingMonths.forEachIndexed { idx, monthTag ->
                                                StatusChip(
                                                    text = monthTag,
                                                    tone = StatusTone.WARNING,
                                                    cornerRadius = 10.dp,
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                    modifier = Modifier.testTag("fees_pending_month_chip_$idx"),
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
                                    LiquidGlassCard(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("fees_policy_card"),
                                        cornerRadius = 24.dp,
                                    ) {
                                        Text(
                                            text = stringResource(R.string.fees_policy_title),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        if (data.lateFinePaise > 0L) {
                                            Text(
                                                text = stringResource(
                                                    R.string.fees_late_fine_format,
                                                    ParentDisplayFormatters.formatRupeesFromPaise(data.lateFinePaise),
                                                ),
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.tertiary,
                                            )
                                        }
                                        val formattedInstDate = ParentDisplayFormatters.formatDate(
                                            raw = data.nextInstallmentDueDate,
                                            isHindi = isHindi,
                                        ).takeIf { it.isNotBlank() && it != "—" }
                                        val formattedInstAmt = if (data.nextInstallmentAmountPaise > 0L) {
                                            ParentDisplayFormatters.formatRupeesFromPaise(data.nextInstallmentAmountPaise)
                                        } else {
                                            null
                                        }
                                        val instLine = when {
                                            formattedInstDate != null && formattedInstAmt != null -> stringResource(
                                                R.string.fees_next_installment_format,
                                                formattedInstDate,
                                                formattedInstAmt,
                                            )
                                            formattedInstDate != null -> stringResource(
                                                R.string.fees_next_installment_only_date_format,
                                                formattedInstDate,
                                            )
                                            formattedInstAmt != null -> stringResource(
                                                R.string.fees_next_installment_only_amount_format,
                                                formattedInstAmt,
                                            )
                                            else -> ""
                                        }
                                        if (instLine.isNotBlank()) {
                                            Text(
                                                text = instLine,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        if (data.policyNote.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = stringResource(R.string.fees_policy_note_title),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            Text(
                                                text = data.policyNote,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.testTag("fees_policy_note_text"),
                                            )
                                        }
                                    }
                                }

                                if (data.installments.isNotEmpty()) {
                                    LiquidGlassCard(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("fees_installments_card"),
                                        cornerRadius = 24.dp,
                                    ) {
                                        Text(
                                            text = stringResource(R.string.fees_installments_title),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        data.installments.forEachIndexed { idx, inst ->
                                            if (idx > 0) {
                                                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("fees_installment_row_$idx"),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Column(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .padding(end = 8.dp),
                                                ) {
                                                    val instLabel = inst.label.ifBlank {
                                                        stringResource(R.string.fees_installment_default_label, idx + 1)
                                                    }
                                                    Text(
                                                        text = instLabel,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.Medium,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                    )
                                                    val formattedDate = ParentDisplayFormatters.formatDate(
                                                        raw = inst.dueDate,
                                                        isHindi = isHindi,
                                                    )
                                                    if (formattedDate.isNotBlank() && formattedDate != "—") {
                                                        Text(
                                                            text = stringResource(R.string.due_by_format, formattedDate),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        )
                                                    }
                                                }
                                                Column(
                                                    horizontalAlignment = Alignment.End,
                                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                                ) {
                                                    Text(
                                                        text = ParentDisplayFormatters.formatRupeesFromPaise(inst.amountPaise),
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (inst.paid) {
                                                            semantics.present
                                                        } else {
                                                            MaterialTheme.colorScheme.tertiary
                                                        },
                                                    )
                                                    StatusChip(
                                                        text = stringResource(
                                                            if (inst.paid) {
                                                                R.string.fees_installment_paid
                                                            } else {
                                                                R.string.fees_installment_pending
                                                            },
                                                        ),
                                                        tone = if (inst.paid) StatusTone.SUCCESS else StatusTone.WARNING,
                                                        cornerRadius = 10.dp,
                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                        textStyle = MaterialTheme.typography.labelSmall,
                                                        modifier = Modifier.testTag("fees_installment_status_$idx"),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                if (data.dueItems.isNotEmpty()) {
                                    LiquidGlassCard(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("fees_due_items_card"),
                                        cornerRadius = 24.dp,
                                    ) {
                                        Text(
                                            text = stringResource(R.string.fees_due_items_title),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        data.dueItems.forEachIndexed { idx, due ->
                                            if (idx > 0) {
                                                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Column(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .padding(end = 8.dp),
                                                ) {
                                                    Text(
                                                        text = due.label,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.Medium,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                    )
                                                    val formattedDue = ParentDisplayFormatters.formatDate(
                                                        raw = due.dueDateLabel,
                                                        isHindi = isHindi,
                                                    )
                                                    if (formattedDue.isNotBlank() && formattedDue != "—") {
                                                        Text(
                                                            text = stringResource(R.string.due_by_format, formattedDue),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = ParentDisplayFormatters.formatRupeesFromPaise(due.amountPaise),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.tertiary,
                                                )
                                            }
                                        }
                                    }
                                }

                                Text(
                                    text = stringResource(R.string.fees_history_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.semantics { heading() },
                                )

                                if (data.receipts.isEmpty() && data.lastReceiptNo.isNotBlank()) {
                                    LiquidGlassCard(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("fees_last_receipt_card"),
                                        cornerRadius = 20.dp,
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.ReceiptLong,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(24.dp),
                                            )
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.fees_last_receipt_title),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                Text(
                                                    text = stringResource(
                                                        R.string.fees_last_receipt_number_format,
                                                        data.lastReceiptNo,
                                                    ),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                            }
                                        }
                                    }
                                } else if (data.receipts.isEmpty()) {
                                    LiquidGlassCard(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("fees_no_receipts_card"),
                                        cornerRadius = 20.dp,
                                    ) {
                                        Text(
                                            text = stringResource(R.string.fees_no_receipts_hint),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }

                                data.receipts.forEachIndexed { index, receipt ->
                                    StaggeredGlassEntrance(index = index) {
                                        LiquidGlassCard(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("receipt_card_${receipt.receiptId}"),
                                            cornerRadius = 24.dp,
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Rounded.ReceiptLong,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(28.dp),
                                                )
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                                ) {
                                                    Text(
                                                        text = if (isHindi) receipt.titleHi else receipt.titleEn,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                    )
                                                    Text(
                                                        text = stringResource(
                                                            R.string.fees_receipt_number_format,
                                                            receipt.receiptId,
                                                        ),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                    val formattedReceiptDate = ParentDisplayFormatters.formatDate(
                                                        raw = receipt.dateLabel,
                                                        isHindi = isHindi,
                                                    )
                                                    val formattedAmt = ParentDisplayFormatters.formatRupeesFromPaise(receipt.amountPaise)
                                                    Text(
                                                        text = "$formattedReceiptDate • $formattedAmt",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontWeight = FontWeight.Medium,
                                                        color = semantics.present,
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(10.dp))
                                            FlowRow(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                if (isDemoSession) {
                                                    DemoBadge()
                                                }
                                                OutlinedButton(
                                                    onClick = { activeReceipt = receipt },
                                                    shape = RoundedCornerShape(14.dp),
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("view_receipt_button_${receipt.receiptId}"),
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.fees_view_receipt),
                                                        style = MaterialTheme.typography.labelLarge,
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
    }

    val receiptToShow = activeReceipt
    if (receiptToShow != null) {
        Dialog(
            onDismissRequest = {
                activeReceipt = null
                onReceiptViewCompleted()
            },
            properties = DialogProperties(decorFitsSystemWindows = true),
        ) {
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("receipt_detail_dialog"),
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
                            text = stringResource(R.string.fees_receipt_detail_title),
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
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(12.dp))
                    ReceiptDetailRow(
                        label = stringResource(R.string.fees_receipt_number_format, receiptToShow.receiptId),
                        value = if (isHindi) receiptToShow.titleHi else receiptToShow.titleEn,
                    )
                    ReceiptDetailRow(
                        label = stringResource(R.string.fees_amount_label),
                        value = ParentDisplayFormatters.formatRupeesFromPaise(receiptToShow.amountPaise),
                    )
                    ReceiptDetailRow(
                        label = stringResource(R.string.fees_date_label),
                        value = ParentDisplayFormatters.formatDate(
                            raw = receiptToShow.dateLabel,
                            isHindi = isHindi,
                        ),
                    )
                    ReceiptDetailRow(
                        label = stringResource(R.string.fees_payment_mode_label),
                        value = (if (isHindi) receiptToShow.paymentModeHi else receiptToShow.paymentModeEn)
                            .ifBlank { "—" },
                    )
                    if (receiptToShow.forMonths.isNotBlank()) {
                        ReceiptDetailRow(
                            label = stringResource(R.string.fees_receipt_for_months_label),
                            value = receiptToShow.forMonths,
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = {
                            activeReceipt = null
                            onReceiptViewCompleted()
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("receipt_detail_close_button"),
                    ) {
                        Text(text = stringResource(R.string.close_label))
                    }
                }
            }
        }
    }
}

@Composable
private fun PendingFeesCard(
    summary: FeesSummary,
    isHindi: Boolean,
    presentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    LiquidGlassCard(
        modifier = modifier,
        elevated = true,
        cornerRadius = 24.dp,
    ) {
        Text(
            text = stringResource(R.string.fees_pending_amount),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = ParentDisplayFormatters.formatRupeesFromPaise(summary.effectiveDuePaise),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = if (summary.effectiveDuePaise > 0L) {
                MaterialTheme.colorScheme.tertiary
            } else {
                presentColor
            },
        )
        val hasDue = summary.effectiveDuePaise > 0L
        Spacer(modifier = Modifier.height(6.dp))
        StatusChip(
            text = stringResource(
                if (hasDue) R.string.fees_status_due else R.string.fees_all_dues_cleared,
            ),
            tone = if (hasDue) StatusTone.WARNING else StatusTone.SUCCESS,
            cornerRadius = 10.dp,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 3.dp),
            textStyle = MaterialTheme.typography.labelSmall,
            modifier = Modifier.testTag(if (hasDue) "fees_due_status_chip" else "fees_all_dues_cleared_chip"),
        )
        val formattedDue = ParentDisplayFormatters.formatDate(
            raw = summary.dueDateLabel,
            isHindi = isHindi,
        )
        if (formattedDue.isNotBlank() && formattedDue != "—") {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(
                    R.string.due_by_format,
                    formattedDue,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PaidFeesCard(
    summary: FeesSummary,
    presentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    LiquidGlassCard(
        modifier = modifier,
        elevated = true,
        cornerRadius = 24.dp,
    ) {
        Text(
            text = stringResource(R.string.fees_paid_total),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = ParentDisplayFormatters.formatRupeesFromPaise(summary.effectivePaidPaise),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = presentColor,
        )
        Spacer(modifier = Modifier.height(6.dp))
        StatusChip(
            text = stringResource(R.string.fees_status_paid),
            tone = StatusTone.SUCCESS,
            cornerRadius = 10.dp,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 3.dp),
            textStyle = MaterialTheme.typography.labelSmall,
        )
    }
}

@Composable
private fun ReceiptDetailRow(
    label: String,
    value: String,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
