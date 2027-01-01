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


@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FeesSummaryStatsSection(
    summary: FeesSummary,
    isHindi: Boolean,
) {
    val hasDue = summary.effectiveDuePaise > 0L
    val totalPaise = ScreenViewStateMappers.computeTotalFeesPaise(summary)
    val fontScale = LocalDensity.current.fontScale
    val dueValue = ParentDisplayFormatters.formatRupeesFromPaise(summary.effectiveDuePaise)
    val paidValue = ParentDisplayFormatters.formatRupeesFromPaise(summary.effectivePaidPaise)

    Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val useSingleColumn = maxWidth < 260.dp || fontScale >= 1.6f
            val useThreeColumns = maxWidth >= 460.dp && fontScale < 1.35f
            when {
                useThreeColumns && totalPaise != null -> Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                ) {
                    StatCard(
                        label = stringResource(R.string.fees_total_amount),
                        value = ParentDisplayFormatters.formatRupeesFromPaise(totalPaise),
                        icon = Icons.Rounded.AccountBalanceWallet,
                        tone = StatusTone.INFO,
                        testTag = "fees_total_stat_card",
                        modifier = Modifier.weight(1f),
                    )
                    StatCard(
                        label = stringResource(R.string.fees_paid_total),
                        value = paidValue,
                        icon = Icons.Rounded.CheckCircle,
                        tone = StatusTone.SUCCESS,
                        testTag = "fees_paid_stat_card",
                        modifier = Modifier.weight(1f),
                    )
                    StatCard(
                        label = stringResource(R.string.fees_pending_amount),
                        value = dueValue,
                        icon = Icons.Rounded.Payments,
                        tone = if (hasDue) StatusTone.WARNING else StatusTone.SUCCESS,
                        testTag = "fees_due_stat_card",
                        modifier = Modifier.weight(1f),
                    )
                }

                !useSingleColumn && totalPaise != null -> Column(
                    verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                    ) {
                        StatCard(
                            label = stringResource(R.string.fees_paid_total),
                            value = paidValue,
                            icon = Icons.Rounded.CheckCircle,
                            tone = StatusTone.SUCCESS,
                            testTag = "fees_paid_stat_card",
                            modifier = Modifier.weight(1f),
                        )
                        StatCard(
                            label = stringResource(R.string.fees_pending_amount),
                            value = dueValue,
                            icon = Icons.Rounded.Payments,
                            tone = if (hasDue) StatusTone.WARNING else StatusTone.SUCCESS,
                            testTag = "fees_due_stat_card",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    StatCard(
                        label = stringResource(R.string.fees_total_amount),
                        value = ParentDisplayFormatters.formatRupeesFromPaise(totalPaise),
                        icon = Icons.Rounded.AccountBalanceWallet,
                        tone = StatusTone.INFO,
                        testTag = "fees_total_stat_card",
                    )
                }

                else -> Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)) {
                    if (totalPaise != null) {
                        StatCard(
                            label = stringResource(R.string.fees_total_amount),
                            value = ParentDisplayFormatters.formatRupeesFromPaise(totalPaise),
                            icon = Icons.Rounded.AccountBalanceWallet,
                            tone = StatusTone.INFO,
                            testTag = "fees_total_stat_card",
                        )
                    }
                    if (summary.hasPaidTotal) {
                        StatCard(
                            label = stringResource(R.string.fees_paid_total),
                            value = paidValue,
                            icon = Icons.Rounded.CheckCircle,
                            tone = StatusTone.SUCCESS,
                            testTag = "fees_paid_stat_card",
                        )
                    }
                    StatCard(
                        label = stringResource(R.string.fees_pending_amount),
                        value = dueValue,
                        icon = Icons.Rounded.Payments,
                        tone = if (hasDue) StatusTone.WARNING else StatusTone.SUCCESS,
                        testTag = "fees_due_stat_card",
                    )
                }
            }
        }

        val formattedDueDate = ParentDisplayFormatters.formatDate(
            raw = summary.dueDateLabel,
            isHindi = isHindi,
        ).takeIf { it.isNotBlank() && it != "—" }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
        ) {
            DesignStatusChip(
                text = stringResource(
                    if (hasDue) R.string.fees_status_due else R.string.fees_all_dues_cleared,
                ),
                tone = if (hasDue) StatusTone.WARNING else StatusTone.SUCCESS,
                testTag = if (hasDue) "fees_due_status_chip" else "fees_all_dues_cleared_chip",
            )
            if (formattedDueDate != null) {
                Text(
                    text = stringResource(R.string.due_by_format, formattedDueDate),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterVertically),
                )
            }
        }
    }
}

@Composable
internal fun FeesPolicyInfoCard(
    data: FeesSummary,
    isHindi: Boolean,
) {
    InfoCard(elevated = false, testTag = "fees_policy_card") {
        Text(
            text = stringResource(R.string.fees_policy_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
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
            Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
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

@Composable
internal fun FeesInstallmentsTimelineCard(
    data: FeesSummary,
    todayIso: String,
    isHindi: Boolean,
) {
    val labelPaid = stringResource(R.string.fees_installment_paid)
    val labelPartial = stringResource(R.string.fees_installment_partial)
    val labelPending = stringResource(R.string.fees_installment_pending)
    val labelOverdue = stringResource(R.string.fees_installment_overdue)

    val timelineItems = data.installments.mapIndexed { idx, inst ->
        val status = ScreenViewStateMappers.classifyInstallmentStatus(inst, todayIso)
        val (statusLabel, tone) = when (status) {
            FeeInstallmentStatus.PAID -> labelPaid to StatusTone.SUCCESS
            FeeInstallmentStatus.PARTIAL -> labelPartial to StatusTone.INFO
            FeeInstallmentStatus.DUE -> labelPending to StatusTone.WARNING
            FeeInstallmentStatus.OVERDUE -> labelOverdue to StatusTone.DANGER
        }
        val title = inst.label.ifBlank {
            stringResource(R.string.fees_installment_default_label, idx + 1)
        }
        val formattedDate = ParentDisplayFormatters.formatDate(
            raw = inst.dueDate,
            isHindi = isHindi,
        ).takeIf { it.isNotBlank() && it != "—" }
        DesignStatusTimelineItem(
            title = title,
            subtitle = formattedDate?.let { stringResource(R.string.due_by_format, it) },
            trailingValue = ParentDisplayFormatters.formatRupeesFromPaise(inst.amountPaise),
            statusLabel = statusLabel,
            tone = tone,
            completed = status == FeeInstallmentStatus.PAID,
            rowTestTag = "fees_installment_row_$idx",
            statusTestTag = "fees_installment_status_$idx",
        )
    }

    InfoCard(elevated = false, testTag = "fees_installments_card") {
        Text(
            text = stringResource(R.string.fees_installments_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))
        DesignStatusTimeline(
            items = timelineItems,
            testTag = "fees_installments_timeline",
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FeeReceiptCard(
    receipt: FeeReceipt,
    isHindi: Boolean,
    isDemoSession: Boolean,
    presentColor: androidx.compose.ui.graphics.Color,
    onViewReceipt: () -> Unit,
) {
    InfoCard(
        elevated = false,
        onClick = onViewReceipt,
        testTag = "receipt_card_${receipt.receiptId}",
    ) {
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
                    text = parentUiStr(isHindi, receipt.titleHi, receipt.titleEn),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.fees_receipt_number_format, receipt.receiptId),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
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
                    color = presentColor,
                )
            }
        }
        Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
        ) {
            FlowRow(
                modifier = Modifier.align(Alignment.CenterVertically),
                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
            ) {
                DesignStatusChip(
                    text = stringResource(
                        if (receipt.isPaid) R.string.fees_status_paid else R.string.fees_status_due,
                    ),
                    tone = if (receipt.isPaid) StatusTone.SUCCESS else StatusTone.WARNING,
                    testTag = "receipt_status_chip_${receipt.receiptId}",
                )
                if (isDemoSession) {
                    DemoBadge()
                }
            }
            SecondaryButton(
                text = stringResource(R.string.fees_view_receipt),
                onClick = onViewReceipt,
                testTag = "view_receipt_button_${receipt.receiptId}",
            )
        }
    }
}
