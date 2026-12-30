package com.example.parent.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.parent.R
import com.example.parent.model.ChildEnrollmentStatus
import com.example.parent.model.ChildSummary
import com.example.parent.model.ParentAnalyticsAndFocusEngine
import com.example.parent.ui.design.AppAvatar
import com.example.parent.ui.design.DesignKeyValueRow
import com.example.parent.ui.design.DesignStatusChip
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.InfoCard
import com.example.parent.ui.design.SecondaryButton
import com.example.parent.ui.design.FormModalSheet
import com.example.parent.ui.theme.DemoBadge
import com.example.parent.ui.theme.ParentDisplayFormatters
import com.example.parent.ui.theme.StatusMessageBox
import com.example.parent.ui.theme.StatusTone
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.parent.model.i18n.parentUiStr
import com.example.parent.model.i18n.parentUiFmt

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChildDigitalIdCardSheet(
    summary: ChildSummary,
    isHindi: Boolean,
    isDemoSession: Boolean,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val child = summary.child
    val transport = child.transport
    val todayIso = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    val gatePassCode = remember(child.admissionNo, child.id, todayIso) {
        val key = child.admissionNo.ifBlank { child.id }
        ParentAnalyticsAndFocusEngine.buildCampusGatePassCode(key, todayIso)
    }
    val verifiedTone = if (child.status == ChildEnrollmentStatus.ACTIVE) {
        StatusTone.SUCCESS
    } else {
        StatusTone.WARNING
    }

    FormModalSheet(
        title = stringResource(R.string.id_card_sheet_title),
        subtitle = child.displaySchool(isHindi),
        onDismissRequest = onDismiss,
        testTag = "digital_id_card_sheet",
        actions = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
            ) {
                var shareError by remember { mutableStateOf(false) }
                SecondaryButton(
                    text = parentUiStr(isHindi, "डिजिटल गेट पास शेयर करें", "Share Digital Gate Pass"),
                    icon = Icons.Rounded.Share,
                    onClick = {
                        val sharePass = buildString {
                            appendLine("${child.displaySchool(isHindi)} — Campus Gate Pass")
                            appendLine("Student: ${child.displayName(isHindi)}")
                            appendLine("Class/Batch: ${child.className} ${child.section}".trim())
                            if (child.admissionNo.isNotBlank()) appendLine("Adm No: ${child.admissionNo}")
                            if (child.rollNumber.isNotBlank()) appendLine("Roll: ${child.rollNumber}")
                            transport?.stopName?.takeIf { it.isNotBlank() }?.let { appendLine("Bus Stop: $it") }
                            appendLine("Daily Verification Code ($todayIso): $gatePassCode")
                        }.trim()
                        shareError = runCatching {
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Campus Gate Pass - ${child.displayName(isHindi)}")
                                putExtra(Intent.EXTRA_TEXT, sharePass)
                            }
                            context.startActivity(Intent.createChooser(intent, null))
                        }.isFailure
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "digital_id_share_pass_button",
                )
                if (shareError) {
                    StatusMessageBox(
                        tone = StatusTone.WARNING,
                        message = parentUiStr(isHindi, "शेयर करने के लिए कोई ऐप उपलब्ध नहीं है।", "No share app available on this device."),
                    )
                }
                SecondaryButton(
                    text = stringResource(R.string.ok_label),
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "digital_id_card_close_button",
                )
            }
        },
    ) {
        InfoCard(
            elevated = true,
            testTag = "digital_id_card_preview",
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
            ) {
                DesignStatusChip(
                    text = stringResource(R.string.id_card_verified_badge),
                    tone = verifiedTone,
                    icon = Icons.Rounded.VerifiedUser,
                    testTag = "digital_id_verified_badge",
                )
                if (isDemoSession && child.isDemo) {
                    DemoBadge()
                }
            }

            Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.md),
            ) {
                AppAvatar(
                    name = child.displayName(isHindi),
                    photoUrl = child.photoUrl,
                    contentDescription = child.displayName(isHindi),
                    size = 56.dp,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = child.displayName(isHindi),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = ParentDisplayFormatters.formatClassAndRoll(
                            className = child.className,
                            section = child.section,
                            rollNumber = "",
                            isHindi = isHindi,
                        ).ifBlank { child.className },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))

            DesignKeyValueRow(
                label = stringResource(R.string.id_card_roll_label),
                value = child.rollNumber.ifBlank { "—" },
            )
            if (child.admissionNo.isNotBlank()) {
                DesignKeyValueRow(
                    label = stringResource(R.string.id_card_adm_label),
                    value = child.admissionNo,
                )
            }
            if (child.session.isNotBlank()) {
                DesignKeyValueRow(
                    label = stringResource(R.string.id_card_session_label),
                    value = child.session,
                )
            }
            if (transport != null && (transport.stopName.isNotBlank() || transport.busName.isNotBlank())) {
                val busText = listOfNotNull(
                    transport.busNumber.takeIf { it.isNotBlank() } ?: transport.busName.takeIf { it.isNotBlank() },
                    transport.stopName.takeIf { it.isNotBlank() },
                ).joinToString(" • ")
                DesignKeyValueRow(
                    label = stringResource(R.string.id_card_bus_label),
                    value = busText,
                )
            }
            Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
            DesignStatusChip(
                text = parentUiFmt(isHindi, "गेट पास ({0}): {1}", "Gate Pass ({0}): {1}", todayIso, gatePassCode),
                tone = StatusTone.INFO,
                icon = Icons.Rounded.QrCode2,
                testTag = "digital_id_gate_pass_chip",
            )
        }
    }
}

@Composable
internal fun ParentHandbookSheet(
    onDismiss: () -> Unit,
) {
    FormModalSheet(
        title = stringResource(R.string.handbook_sheet_title),
        onDismissRequest = onDismiss,
        testTag = "parent_handbook_sheet",
        actions = {
            SecondaryButton(
                text = stringResource(R.string.ok_label),
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                testTag = "parent_handbook_close_button",
            )
        },
    ) {
        val sections = listOf(
            Triple(Icons.Rounded.CalendarMonth, R.string.handbook_attendance_title, R.string.handbook_attendance_body),
            Triple(Icons.AutoMirrored.Rounded.MenuBook, R.string.handbook_homework_title, R.string.handbook_homework_body),
            Triple(Icons.Rounded.DirectionsBus, R.string.handbook_bus_title, R.string.handbook_bus_body),
            Triple(Icons.Rounded.Payments, R.string.handbook_fees_title, R.string.handbook_fees_body),
        )
        Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm)) {
            sections.forEach { (icon, titleRes, bodyRes) ->
                InfoCard(elevated = false) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = stringResource(titleRes),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(modifier = Modifier.height(DesignTokens.Spacing.xxs))
                    Text(
                        text = stringResource(bodyRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
