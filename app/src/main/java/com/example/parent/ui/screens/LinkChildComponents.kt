package com.example.parent.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.parent.R
import com.example.parent.data.LinkCodeValidator
import com.example.parent.data.PreparedLinkConfirmation
import com.example.parent.ui.theme.LiquidGlassCard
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
) {
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current
    var clipboardEmptyHint by remember { mutableStateOf(false) }

    val validation = LinkCodeValidator.validate(codeInput)
    val localError = when {
        cooldownRemainingMinutes > 0 -> stringResource(
            R.string.link_child_error_rate_limited,
            cooldownRemainingMinutes,
        )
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
        cooldownRemainingMinutes <= 0 &&
        validation is LinkCodeValidator.ValidationResult.Valid

    LiquidGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag(cardTestTag),
        elevated = true,
        cornerRadius = 26.dp,
        contentPadding = PaddingValues(22.dp),
    ) {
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
            OutlinedTextField(
                value = codeInput,
                onValueChange = { raw ->
                    clipboardEmptyHint = false
                    onCodeInputChange(LinkCodeValidator.normalizeInput(raw))
                },
                label = { Text(stringResource(R.string.link_child_code_hint)) },
                supportingText = {
                    val support = localError ?: stringResource(R.string.link_child_helper_text)
                    Text(
                        text = support,
                        color = if (localError != null) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.testTag("link_child_code_supporting"),
                    )
                },
                isError = localError != null,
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
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("link_child_code_input"),
            )
            OutlinedButton(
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
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("link_child_paste_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentPaste,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(R.string.link_child_paste_button))
            }
            Button(
                onClick = onSubmitCode,
                enabled = canSubmit,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("link_child_submit_button"),
            ) {
                if (isSubmitting) {
                    LogoLoadingInline(size = 20.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = stringResource(R.string.link_child_loading_message))
                } else {
                    Text(text = stringResource(R.string.link_child_submit_button))
                }
            }
            if (onDismiss != null) {
                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !isSubmitting,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("link_child_cancel_button"),
                ) {
                    Text(text = stringResource(R.string.cancel_label))
                }
            }
        }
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
    AlertDialog(
        onDismissRequest = {
            if (!isSubmitting) onDismiss()
        },
        modifier = Modifier.testTag("link_child_confirm_dialog"),
        title = {
            Text(
                text = stringResource(R.string.link_child_confirm_title),
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            Text(
                text = stringResource(
                    R.string.link_child_confirm_message,
                    displayChild,
                    displaySchool,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("link_child_confirm_message"),
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !isSubmitting,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("link_child_confirm_button"),
            ) {
                Text(text = stringResource(R.string.link_child_confirm_cta))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSubmitting,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("link_child_confirm_cancel_button"),
            ) {
                Text(text = stringResource(R.string.cancel_label))
            }
        },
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
    Dialog(
        onDismissRequest = {
            if (!isSubmitting) onDismiss()
        },
        properties = DialogProperties(
            dismissOnBackPress = !isSubmitting,
            dismissOnClickOutside = !isSubmitting,
            decorFitsSystemWindows = true,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            LinkChildFormCard(
                codeInput = codeInput,
                onCodeInputChange = onCodeInputChange,
                onSubmitCode = onSubmitCode,
                isSubmitting = isSubmitting,
                errorMessage = errorMessage,
                cooldownRemainingMinutes = cooldownRemainingMinutes,
                cardTestTag = "add_child_dialog",
                onDismiss = onDismiss,
            )
        }
    }
}

/**
 * Compact non-blocking banner shown when the device is offline while locally cached child records
 * are still available to browse safely.
 */
@Composable
fun OfflineCachedDataBanner(
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.88f),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("offline_cached_banner"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.CloudOff,
                contentDescription = stringResource(R.string.offline_cached_banner_title),
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(20.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.offline_cached_banner_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                    text = stringResource(R.string.offline_cached_banner_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
    }
}
