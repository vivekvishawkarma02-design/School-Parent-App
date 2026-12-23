package com.example.parent.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.parent.R
import com.example.parent.data.LinkCodeValidator
import com.example.parent.data.PreparedLinkConfirmation
import com.example.parent.ui.design.ConfirmDialog
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.FormField
import com.example.parent.ui.design.InfoCard
import com.example.parent.ui.design.OfflineBanner
import com.example.parent.ui.design.SecondaryButton
import com.example.parent.ui.design.ShortDialog
import com.example.parent.ui.theme.LogoLoadingInline

/**
 * Reusable link-code entry card used both in the empty state on Home and inside the Add Child dialog.
 * Preserves `<orgId>` casing before `~`, uppercases/cleans `<CODE>` after `~`, offers a Paste button,
 * and shows clear inline validation / rate-limit errors while using [LogoLoadingInline] during lookup.
 */
@Composable
fun LinkChildFormCard(
    codeInput: String,
    onCodeInputChange: (String) -> Unit,
    onSubmitCode: () -> Unit,
    isSubmitting: Boolean,
    errorMessage: String?,
    cooldownRemainingMinutes: Int,
    modifier: Modifier = Modifier,
    cardTestTag: String = "link_child_empty_screen",
    onDismiss: (() -> Unit)? = null,
    wrapInCard: Boolean = true,
    cooldownRemainingSeconds: Int = cooldownRemainingMinutes * 60,
) {
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current
    var clipboardEmptyHint by remember { mutableStateOf(false) }

    val validation = LinkCodeValidator.validate(codeInput)
    val initialCooldownSeconds = remember(cooldownRemainingSeconds, cooldownRemainingMinutes) {
        if (cooldownRemainingSeconds > 0) cooldownRemainingSeconds else cooldownRemainingMinutes * 60
    }
    val liveCooldownSeconds = rememberLiveCooldownSeconds(initialCooldownSeconds)
    val isLockedOut = liveCooldownSeconds > 0
    val cooldownMessage = cooldownBannerText(liveCooldownSeconds)
    val cooldownA11y = cooldownAccessibilityText(liveCooldownSeconds)
    val localError = when {
        isLockedOut -> cooldownMessage
        !errorMessage.isNullOrBlank() -> errorMessage
        clipboardEmptyHint -> stringResource(R.string.link_child_paste_empty)
        codeInput.isNotEmpty() && validation is LinkCodeValidator.ValidationResult.BareLegacyCode ->
            stringResource(R.string.link_child_error_bare_legacy)
        codeInput.isNotEmpty() && validation is LinkCodeValidator.ValidationResult.AmbiguousCharacters ->
            stringResource(R.string.link_child_error_ambiguous)
        codeInput.isNotEmpty() && validation is LinkCodeValidator.ValidationResult.InvalidCharacters ->
            stringResource(R.string.link_child_error_invalid_format)
        else -> null
    }
    val canSubmit = !isSubmitting &&
        !isLockedOut &&
        validation is LinkCodeValidator.ValidationResult.Valid

    val content: @Composable ColumnScope.() -> Unit = {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(56.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Link,
                        contentDescription = stringResource(R.string.link_child_title),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
            Text(
                text = stringResource(R.string.link_child_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.link_child_instruction),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            FormField(
                value = codeInput,
                onValueChange = { raw ->
                    clipboardEmptyHint = false
                    onCodeInputChange(LinkCodeValidator.normalizeInput(raw))
                },
                label = stringResource(R.string.link_child_code_hint),
                helperText = stringResource(R.string.link_child_helper_text),
                errorText = localError,
                singleLine = true,
                enabled = !isSubmitting,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Ascii,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        if (canSubmit) {
                            onSubmitCode()
                        }
                    },
                ),
                testTag = "link_child_code_input",
                supportingTextTestTag = "link_child_code_supporting",
            )
            SecondaryButton(
                text = stringResource(R.string.link_child_paste_button),
                onClick = {
                    val clip = clipboardManager.getText()?.text.orEmpty()
                    val normalized = LinkCodeValidator.normalizeInput(clip)
                    if (normalized.isBlank()) {
                        clipboardEmptyHint = true
                    } else {
                        clipboardEmptyHint = false
                        onCodeInputChange(normalized)
                    }
                },
                enabled = !isSubmitting,
                icon = Icons.Rounded.ContentPaste,
                modifier = Modifier.fillMaxWidth(),
                testTag = "link_child_paste_button",
            )
            Button(
                onClick = onSubmitCode,
                enabled = canSubmit,
                shape = RoundedCornerShape(DesignTokens.Radius.button),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .semantics {
                        if (isLockedOut) {
                            contentDescription = cooldownA11y
                        }
                    }
                    .testTag("link_child_submit_button"),
            ) {
                when {
                    isSubmitting -> {
                        LogoLoadingInline(size = 20.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = stringResource(R.string.link_child_loading_message))
                    }
                    isLockedOut -> Text(text = cooldownButtonLabel(liveCooldownSeconds))
                    else -> Text(text = stringResource(R.string.link_child_submit_button))
                }
            }
            if (onDismiss != null) {
                SecondaryButton(
                    text = stringResource(R.string.cancel_label),
                    onClick = onDismiss,
                    enabled = !isSubmitting,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "link_child_cancel_button",
                )
            }
        }
    }

    if (wrapInCard) {
        InfoCard(
            modifier = modifier.fillMaxWidth(),
            elevated = true,
            contentPadding = PaddingValues(DesignTokens.Spacing.lg),
            testTag = cardTestTag,
            content = content,
        )
    } else {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .testTag(cardTestTag),
            content = content,
        )
    }
}

@Composable
fun LinkChildConfirmationDialog(
    prepared: PreparedLinkConfirmation,
    isSubmitting: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val displayChild = prepared.childName.ifBlank { prepared.childKey }
    val displaySchool = prepared.schoolDisplayName.ifBlank {
        stringResource(R.string.school_fallback_name)
    }
    ConfirmDialog(
        title = stringResource(R.string.link_child_confirm_title),
        message = stringResource(
            R.string.link_child_confirm_message,
            displayChild,
            displaySchool,
        ),
        confirmLabel = stringResource(R.string.link_child_confirm_cta),
        cancelLabel = stringResource(R.string.cancel_label),
        confirmEnabled = !isSubmitting,
        dismissEnabled = !isSubmitting,
        dismissAfterConfirm = false,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        dialogTestTag = "link_child_confirm_dialog",
        messageTestTag = "link_child_confirm_message",
        confirmTestTag = "link_child_confirm_button",
        cancelTestTag = "link_child_confirm_cancel_button",
    )
}

@Composable
fun AddChildDialog(
    codeInput: String,
    onCodeInputChange: (String) -> Unit,
    onSubmitCode: () -> Unit,
    onDismiss: () -> Unit,
    isSubmitting: Boolean,
    errorMessage: String?,
    cooldownRemainingMinutes: Int,
) {
    ShortDialog(
        onDismissRequest = {
            if (!isSubmitting) onDismiss()
        },
        title = null,
        dismissOnBackPress = !isSubmitting,
        dismissOnClickOutside = !isSubmitting,
        testTag = "add_child_dialog",
    ) {
        LinkChildFormCard(
            codeInput = codeInput,
            onCodeInputChange = onCodeInputChange,
            onSubmitCode = onSubmitCode,
            isSubmitting = isSubmitting,
            errorMessage = errorMessage,
            cooldownRemainingMinutes = cooldownRemainingMinutes,
            cardTestTag = "add_child_form_content",
            onDismiss = onDismiss,
            wrapInCard = false,
        )
    }
}

/**
 * Compact non-blocking banner shown when the device is offline while locally cached child records
 * are still available to browse safely.
 */
@Composable
fun OfflineCachedDataBanner(
    modifier: Modifier = Modifier,
    isOffline: Boolean = true,
) {
    OfflineBanner(
        modifier = modifier,
        isOffline = isOffline,
    )
}
