package com.example.parent.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.parent.R
import com.example.parent.data.AccountDeletionErrorKind
import com.example.parent.data.AccountDeletionPhase
import com.example.parent.data.AccountDeletionUiState
import com.example.parent.data.LegalSupportConfig
import com.example.parent.ui.theme.AppTopHeader
import com.example.parent.ui.theme.LiquidGlassCard
import com.example.parent.ui.theme.LogoLoadingInline
import com.example.parent.ui.theme.StatusMessageBox
import com.example.parent.ui.theme.StatusTone
import com.example.parent.ui.theme.rememberScrollBottomPadding
import com.example.parent.ui.theme.systemBottomInsetPaddingIfNotConsumed
import com.example.parent.ui.theme.systemHorizontalCutoutPaddingIfNotConsumed

enum class InfoPlaceholderType {
    DELETE_ACCOUNT,
    PRIVACY_POLICY,
    TERMS_OF_SERVICE,
}

@Composable
fun InfoPlaceholderScreen(
    type: InfoPlaceholderType,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    isDemoSession: Boolean = true,
    legalSupportConfig: LegalSupportConfig = LegalSupportConfig(),
    deletionState: AccountDeletionUiState = AccountDeletionUiState(),
    onDeleteAccountConfirm: () -> Unit = {},
    onFinishDeletion: () -> Unit = {},
    onResetDeletion: () -> Unit = {},
) {
    val handleBack = {
        if (!deletionState.isBusy) {
            if (type == InfoPlaceholderType.DELETE_ACCOUNT && deletionState.phase == AccountDeletionPhase.SUCCESS) {
                onFinishDeletion()
            } else {
                if (type == InfoPlaceholderType.DELETE_ACCOUNT) {
                    onResetDeletion()
                }
                onBack()
            }
        }
    }
    BackHandler(onBack = handleBack)

    val titleRes = when (type) {
        InfoPlaceholderType.DELETE_ACCOUNT -> R.string.delete_request_title
        InfoPlaceholderType.PRIVACY_POLICY -> R.string.privacy_placeholder_title
        InfoPlaceholderType.TERMS_OF_SERVICE -> R.string.terms_placeholder_title
    }

    val bottomPadding = rememberScrollBottomPadding()
    Column(
        modifier = modifier
            .fillMaxSize()
            .systemHorizontalCutoutPaddingIfNotConsumed()
            .systemBottomInsetPaddingIfNotConsumed()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        AppTopHeader(
            title = stringResource(titleRes),
            titleStyle = MaterialTheme.typography.titleLarge,
            onBackClick = handleBack,
            backButtonTestTag = "placeholder_back_button",
            showDemoBadge = isDemoSession,
            applySystemTopInsets = true,
            headerTestTag = "placeholder_header",
            horizontalPadding = 0.dp,
            topSpacingAfterInset = 0.dp,
            bottomSpacing = 0.dp,
        )

        if (type == InfoPlaceholderType.DELETE_ACCOUNT) {
            AccountDeletionContent(
                isDemoSession = isDemoSession,
                deletionState = deletionState,
                onConfirmDelete = onDeleteAccountConfirm,
                onFinishDeletion = onFinishDeletion,
                onBack = handleBack,
            )
        } else {
            LegalDraftSkeletonCard(
                type = type,
                legalSupportConfig = legalSupportConfig,
                onBack = handleBack,
            )
        }
    }
}

@Composable
private fun LegalDraftSkeletonCard(
    type: InfoPlaceholderType,
    legalSupportConfig: LegalSupportConfig,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var linkLaunchError by rememberSaveable { mutableStateOf(false) }

    val introRes = if (type == InfoPlaceholderType.PRIVACY_POLICY) {
        R.string.privacy_placeholder_body
    } else {
        R.string.terms_placeholder_body
    }
    val configuredUrl = if (type == InfoPlaceholderType.PRIVACY_POLICY) {
        legalSupportConfig.privacyPolicyUrl
    } else {
        legalSupportConfig.termsUrl
    }
    val sections = if (type == InfoPlaceholderType.PRIVACY_POLICY) {
        listOf(
            R.string.privacy_section_1_title to R.string.privacy_section_1_body,
            R.string.privacy_section_2_title to R.string.privacy_section_2_body,
            R.string.privacy_section_3_title to R.string.privacy_section_3_body,
            R.string.privacy_section_4_title to R.string.privacy_section_4_body,
        )
    } else {
        listOf(
            R.string.terms_section_1_title to R.string.terms_section_1_body,
            R.string.terms_section_2_title to R.string.terms_section_2_body,
            R.string.terms_section_3_title to R.string.terms_section_3_body,
        )
    }

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("placeholder_body_card"),
        elevated = true,
        cornerRadius = 26.dp,
    ) {
        StatusMessageBox(
            tone = StatusTone.WARNING,
            message = stringResource(R.string.legal_draft_notice),
            cornerRadius = 14.dp,
            contentPadding = PaddingValues(12.dp),
            testTag = "legal_draft_notice",
        )
        Spacer(modifier = Modifier.height(10.dp))
        if (configuredUrl.isNotBlank()) {
            OutlinedButton(
                onClick = {
                    linkLaunchError = !launchSafeExternalUrl(context, configuredUrl)
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("legal_external_url_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(R.string.legal_open_online_button))
            }
            if (linkLaunchError) {
                Spacer(modifier = Modifier.height(8.dp))
                StatusMessageBox(
                    tone = StatusTone.WARNING,
                    message = stringResource(R.string.legal_open_link_failed),
                    cornerRadius = 12.dp,
                    contentPadding = PaddingValues(10.dp),
                    testTag = "legal_link_error_box",
                )
            }
        } else {
            StatusMessageBox(
                tone = StatusTone.INFO,
                message = stringResource(R.string.legal_link_not_set_yet),
                icon = Icons.Rounded.Info,
                cornerRadius = 14.dp,
                contentPadding = PaddingValues(12.dp),
                testTag = "legal_link_not_set_box",
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.legal_last_updated),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(introRes),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider()

        sections.forEach { (secTitleRes, secBodyRes) ->
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(secTitleRes),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(secBodyRes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(modifier = Modifier.height(18.dp))
        Button(
            onClick = onBack,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("placeholder_ack_button"),
        ) {
            Text(text = stringResource(R.string.delete_request_ack_button))
        }
    }
}

@Composable
private fun AccountDeletionContent(
    isDemoSession: Boolean,
    deletionState: AccountDeletionUiState,
    onConfirmDelete: () -> Unit,
    onFinishDeletion: () -> Unit,
    onBack: () -> Unit,
) {
    var selectedReason by rememberSaveable { mutableIntStateOf(0) }
    var confirmed by rememberSaveable { mutableStateOf(false) }
    var showConfirmDialog by rememberSaveable { mutableStateOf(false) }

    val reasons = listOf(
        R.string.delete_reason_no_longer_needed,
        R.string.delete_reason_switch_account,
        R.string.delete_reason_privacy,
    )

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("placeholder_body_card"),
        elevated = true,
        cornerRadius = 26.dp,
    ) {
        if (deletionState.phase == AccountDeletionPhase.SUCCESS) {
            val successMsgRes = if (deletionState.completedDemoOnly || isDemoSession) {
                R.string.delete_success_demo_body
            } else {
                R.string.delete_success_body
            }
            StatusMessageBox(
                tone = StatusTone.SUCCESS,
                title = stringResource(R.string.delete_success_title),
                message = stringResource(successMsgRes),
                icon = Icons.Rounded.CheckCircle,
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(14.dp),
                testTag = "delete_success_banner",
            )
            Spacer(modifier = Modifier.height(18.dp))
            Button(
                onClick = onFinishDeletion,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .height(48.dp)
                    .testTag("delete_done_sign_out_button"),
            ) {
                Text(text = stringResource(R.string.delete_done_sign_out_button))
            }
            return@LiquidGlassCard
        }

        Text(
            text = stringResource(R.string.delete_request_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(12.dp))

        StatusMessageBox(
            tone = StatusTone.WARNING,
            title = stringResource(R.string.delete_what_deleted_title),
            message = stringResource(R.string.delete_what_deleted_body),
            icon = Icons.Rounded.WarningAmber,
            cornerRadius = 14.dp,
            contentPadding = PaddingValues(12.dp),
            testTag = "delete_what_deleted_box",
        )
        Spacer(modifier = Modifier.height(10.dp))

        StatusMessageBox(
            tone = StatusTone.INFO,
            title = stringResource(R.string.delete_what_stays_title),
            message = stringResource(R.string.delete_what_stays_body),
            icon = Icons.Rounded.Info,
            cornerRadius = 14.dp,
            contentPadding = PaddingValues(12.dp),
            testTag = "delete_what_stays_box",
        )

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider()
        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = stringResource(R.string.delete_reason_label),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(modifier = Modifier.height(6.dp))

        reasons.forEachIndexed { idx, reasonRes ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable(enabled = !deletionState.isBusy) { selectedReason = idx }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(
                    selected = selectedReason == idx,
                    onClick = { if (!deletionState.isBusy) selectedReason = idx },
                    enabled = !deletionState.isBusy,
                )
                Text(
                    text = stringResource(reasonRes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clickable(enabled = !deletionState.isBusy) { confirmed = !confirmed }
                .padding(vertical = 4.dp)
                .testTag("delete_confirm_checkbox_row"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = confirmed,
                onCheckedChange = { if (!deletionState.isBusy) confirmed = it },
                enabled = !deletionState.isBusy,
                modifier = Modifier.testTag("delete_confirm_checkbox"),
            )
            Text(
                text = stringResource(R.string.delete_confirm_checkbox),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
        }

        deletionStatusMessageRes(deletionState)?.let { msgRes ->
            Spacer(modifier = Modifier.height(10.dp))
            StatusMessageBox(
                tone = StatusTone.DANGER,
                message = stringResource(msgRes),
                icon = Icons.Rounded.ErrorOutline,
                cornerRadius = 14.dp,
                contentPadding = PaddingValues(12.dp),
                testTag = "delete_status_banner",
            )
        }

        if (deletionState.isBusy) {
            Spacer(modifier = Modifier.height(12.dp))
            val progressRes = when (deletionState.phase) {
                AccountDeletionPhase.DELETING_LINKS -> R.string.delete_progress_unlinking
                AccountDeletionPhase.DELETING_AUTH -> R.string.delete_progress_auth
                AccountDeletionPhase.REAUTHENTICATING -> R.string.delete_progress_reauth
                AccountDeletionPhase.CLEARING_LOCAL -> R.string.delete_progress_local
                else -> R.string.feedback_loading_default
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("delete_progress_indicator"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                LogoLoadingInline(size = 20.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(progressRes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Button(
            onClick = { showConfirmDialog = true },
            enabled = confirmed && !deletionState.isBusy,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .height(48.dp)
                .testTag("delete_account_confirm_trigger"),
        ) {
            Icon(
                imageVector = Icons.Rounded.DeleteForever,
                contentDescription = null,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = stringResource(R.string.delete_action_button))
        }
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = onBack,
            enabled = !deletionState.isBusy,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .height(48.dp)
                .testTag("placeholder_ack_button"),
        ) {
            Text(text = stringResource(R.string.delete_request_ack_button))
        }
    }

    if (showConfirmDialog && !deletionState.isBusy) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("delete_account_confirm_dialog"),
            title = {
                Text(
                    text = stringResource(R.string.delete_confirm_dialog_title),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.delete_confirm_dialog_message),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDialog = false
                        onConfirmDelete()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("delete_account_dialog_confirm"),
                ) {
                    Text(text = stringResource(R.string.delete_confirm_dialog_cta))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showConfirmDialog = false },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("delete_account_dialog_cancel"),
                ) {
                    Text(
                        text = stringResource(R.string.cancel_label),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            },
        )
    }
}

private fun deletionStatusMessageRes(state: AccountDeletionUiState): Int? = when (state.phase) {
    AccountDeletionPhase.OFFLINE_BLOCKED -> R.string.delete_offline_error
    AccountDeletionPhase.REQUIRES_REAUTH -> when (state.errorKind) {
        AccountDeletionErrorKind.REAUTH_CANCELLED -> R.string.delete_reauth_cancelled_error
        else -> R.string.delete_reauth_failed_error
    }
    AccountDeletionPhase.ERROR -> when (state.errorKind) {
        AccountDeletionErrorKind.UNLINK_PERMISSION_DENIED -> R.string.delete_unlink_denied_error
        AccountDeletionErrorKind.UNLINK_FAILED -> R.string.delete_unlink_failed_error
        AccountDeletionErrorKind.OFFLINE -> R.string.delete_offline_error
        AccountDeletionErrorKind.REAUTH_CANCELLED -> R.string.delete_reauth_cancelled_error
        AccountDeletionErrorKind.REAUTH_FAILED -> R.string.delete_reauth_failed_error
        AccountDeletionErrorKind.AUTH_DELETE_FAILED,
        AccountDeletionErrorKind.NONE,
        -> R.string.delete_auth_failed_error
    }
    else -> null
}
