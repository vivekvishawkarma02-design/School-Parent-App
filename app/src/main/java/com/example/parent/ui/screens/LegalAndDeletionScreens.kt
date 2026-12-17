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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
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
import com.example.parent.ui.design.ConfirmDialog
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.DestructiveButton
import com.example.parent.ui.design.InfoCard
import com.example.parent.ui.design.PrimaryButton
import com.example.parent.ui.design.ScreenScaffold
import com.example.parent.ui.design.SecondaryButton
import com.example.parent.ui.theme.AppTopHeader
import com.example.parent.ui.theme.LogoLoadingInline
import com.example.parent.ui.theme.StatusMessageBox
import com.example.parent.ui.theme.StatusTone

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

    ScreenScaffold(modifier = modifier) { bottomPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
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
    val configuredUrl = LegalSupportConfig.sanitizeLegalUrl(
        if (type == InfoPlaceholderType.PRIVACY_POLICY) {
            legalSupportConfig.privacyPolicyUrl
        } else {
            legalSupportConfig.termsUrl
        },
    )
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

    InfoCard(
        modifier = Modifier.fillMaxWidth(),
        elevated = true,
        testTag = "placeholder_body_card",
    ) {
        StatusMessageBox(
            tone = StatusTone.WARNING,
            message = stringResource(R.string.legal_draft_notice),
            cornerRadius = DesignTokens.Radius.card,
            contentPadding = PaddingValues(12.dp),
            testTag = "legal_draft_notice",
        )
        Spacer(modifier = Modifier.height(10.dp))
        if (configuredUrl.isNotBlank()) {
            SecondaryButton(
                text = stringResource(R.string.legal_open_online_button),
                onClick = {
                    linkLaunchError = !launchSafeExternalUrl(context, configuredUrl)
                },
                icon = Icons.AutoMirrored.Rounded.OpenInNew,
                modifier = Modifier.fillMaxWidth(),
                testTag = "legal_external_url_button",
            )
            if (linkLaunchError) {
                Spacer(modifier = Modifier.height(8.dp))
                StatusMessageBox(
                    tone = StatusTone.WARNING,
                    message = stringResource(R.string.legal_open_link_failed),
                    cornerRadius = DesignTokens.Radius.card,
                    contentPadding = PaddingValues(10.dp),
                    testTag = "legal_link_error_box",
                )
            }
        } else {
            StatusMessageBox(
                tone = StatusTone.INFO,
                message = stringResource(R.string.legal_link_not_set_yet),
                icon = Icons.Rounded.Info,
                cornerRadius = DesignTokens.Radius.card,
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
        PrimaryButton(
            text = stringResource(R.string.delete_request_ack_button),
            onClick = onBack,
            modifier = Modifier.fillMaxWidth(),
            testTag = "placeholder_ack_button",
        )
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

    InfoCard(
        modifier = Modifier.fillMaxWidth(),
        elevated = true,
        testTag = "placeholder_body_card",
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
                cornerRadius = DesignTokens.Radius.card,
                contentPadding = PaddingValues(14.dp),
                testTag = "delete_success_banner",
            )
            Spacer(modifier = Modifier.height(18.dp))
            PrimaryButton(
                text = stringResource(R.string.delete_done_sign_out_button),
                onClick = onFinishDeletion,
                modifier = Modifier.fillMaxWidth(),
                testTag = "delete_done_sign_out_button",
            )
            return@InfoCard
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
            cornerRadius = DesignTokens.Radius.card,
            contentPadding = PaddingValues(12.dp),
            testTag = "delete_what_deleted_box",
        )
        Spacer(modifier = Modifier.height(10.dp))

        StatusMessageBox(
            tone = StatusTone.INFO,
            title = stringResource(R.string.delete_what_stays_title),
            message = stringResource(R.string.delete_what_stays_body),
            icon = Icons.Rounded.Info,
            cornerRadius = DesignTokens.Radius.card,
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
                cornerRadius = DesignTokens.Radius.card,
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
        DestructiveButton(
            text = stringResource(R.string.delete_action_button),
            onClick = { showConfirmDialog = true },
            enabled = confirmed && !deletionState.isBusy,
            icon = Icons.Rounded.DeleteForever,
            modifier = Modifier.fillMaxWidth(),
            testTag = "delete_account_confirm_trigger",
        )
        Spacer(modifier = Modifier.height(10.dp))
        SecondaryButton(
            text = stringResource(R.string.delete_request_ack_button),
            onClick = onBack,
            enabled = !deletionState.isBusy,
            modifier = Modifier.fillMaxWidth(),
            testTag = "placeholder_ack_button",
        )
    }

    if (showConfirmDialog && !deletionState.isBusy) {
        ConfirmDialog(
            title = stringResource(R.string.delete_confirm_dialog_title),
            message = stringResource(R.string.delete_confirm_dialog_message),
            confirmLabel = stringResource(R.string.delete_confirm_dialog_cta),
            cancelLabel = stringResource(R.string.cancel_label),
            isDestructive = true,
            onConfirm = onConfirmDelete,
            onDismiss = { showConfirmDialog = false },
            dialogTestTag = "delete_account_confirm_dialog",
            confirmTestTag = "delete_account_dialog_confirm",
            cancelTestTag = "delete_account_dialog_cancel",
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
