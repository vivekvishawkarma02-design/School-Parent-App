package com.example.parent.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PersonAddAlt1
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.parent.R
import com.example.parent.data.ChildJoinTokenResolver
import com.example.parent.data.LinkCodeValidator
import com.example.parent.data.ResolvedChildJoinToken
import com.example.parent.data.SchoolCodeNormalizer
import com.example.parent.data.SchoolOrgRecord
import com.example.parent.ui.state.AddChildFlowUiState
import com.example.parent.ui.state.AddChildStep
import com.example.parent.ui.theme.LiquidGlassCard
import com.example.parent.ui.theme.LogoLoadingInline
import com.example.parent.ui.theme.StatusChip
import com.example.parent.ui.theme.StatusMessageBox
import com.example.parent.ui.theme.StatusTone

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TwoStepAddChildCard(
    state: AddChildFlowUiState,
    isDemoSession: Boolean,
    onSchoolCodeChange: (String) -> Unit,
    onFindSchool: () -> Unit,
    onChangeSchool: () -> Unit,
    onChildCodeChange: (String) -> Unit,
    onSubmitChildCode: () -> Unit,
    onAdvancedTokenChange: (String) -> Unit,
    onSubmitAdvancedToken: () -> Unit,
    onOpenAdvancedToken: () -> Unit,
    onBackToTwoStep: () -> Unit,
    modifier: Modifier = Modifier,
    cardTestTag: String = "two_step_add_child_card",
    onDismiss: (() -> Unit)? = null,
) {
    val isBusy = state.isLookingUpSchool || state.isSubmittingChild

    LiquidGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag(cardTestTag),
        elevated = true,
        cornerRadius = 26.dp,
        contentPadding = PaddingValues(20.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val badgeText = when (state.step) {
                AddChildStep.SCHOOL_CODE -> stringResource(R.string.add_child_step_1_badge)
                AddChildStep.CHILD_CODE -> stringResource(R.string.add_child_step_2_badge)
                AddChildStep.ADVANCED_FULL_TOKEN -> stringResource(R.string.add_child_advanced_badge)
            }
            val badgeTone = when (state.step) {
                AddChildStep.SCHOOL_CODE -> StatusTone.INFO
                AddChildStep.CHILD_CODE -> StatusTone.SUCCESS
                AddChildStep.ADVANCED_FULL_TOKEN -> StatusTone.NEUTRAL
            }
            StatusChip(
                text = badgeText,
                tone = badgeTone,
                cornerRadius = 10.dp,
                modifier = Modifier.testTag("add_child_step_badge"),
            )

            when (state.step) {
                AddChildStep.SCHOOL_CODE -> Step1SchoolLookupContent(
                    state = state,
                    isBusy = isBusy,
                    onSchoolCodeChange = onSchoolCodeChange,
                    onFindSchool = onFindSchool,
                    onOpenAdvancedToken = onOpenAdvancedToken,
                )

                AddChildStep.CHILD_CODE -> Step2ChildCodeContent(
                    state = state,
                    isDemoSession = isDemoSession,
                    isBusy = isBusy,
                    onChangeSchool = onChangeSchool,
                    onChildCodeChange = onChildCodeChange,
                    onSubmitChildCode = onSubmitChildCode,
                    onOpenAdvancedToken = onOpenAdvancedToken,
                )

                AddChildStep.ADVANCED_FULL_TOKEN -> AdvancedFullTokenContent(
                    state = state,
                    isBusy = isBusy,
                    onAdvancedTokenChange = onAdvancedTokenChange,
                    onSubmitAdvancedToken = onSubmitAdvancedToken,
                    onBackToTwoStep = onBackToTwoStep,
                )
            }

            if (onDismiss != null) {
                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("add_child_cancel_button"),
                ) {
                    Text(text = stringResource(R.string.cancel_label))
                }
            }
        }
    }
}

@Composable
private fun Step1SchoolLookupContent(
    state: AddChildFlowUiState,
    isBusy: Boolean,
    onSchoolCodeChange: (String) -> Unit,
    onFindSchool: () -> Unit,
    onOpenAdvancedToken: () -> Unit,
) {
    val schoolValidation = SchoolCodeNormalizer.validate(state.schoolCodeInput)
    val canSearch = !isBusy && schoolValidation is SchoolCodeNormalizer.ValidationResult.Valid

    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.size(54.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Rounded.Apartment,
                contentDescription = stringResource(R.string.find_school_title),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(28.dp),
            )
        }
    }
    Text(
        text = stringResource(R.string.find_school_title),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .semantics { heading() }
            .testTag("find_school_heading"),
    )
    Text(
        text = stringResource(R.string.find_school_subtitle),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )

    OutlinedTextField(
        value = state.schoolCodeInput,
        onValueChange = onSchoolCodeChange,
        label = { Text(stringResource(R.string.school_code_label)) },
        supportingText = {
            Text(
                text = stringResource(R.string.school_code_helper),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        isError = state.schoolError != null,
        singleLine = true,
        enabled = !isBusy,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Characters,
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Ascii,
            imeAction = ImeAction.Search,
        ),
        keyboardActions = KeyboardActions(
            onSearch = { if (canSearch) onFindSchool() },
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("school_code_input"),
    )

    val schoolErr = state.schoolError
    if (schoolErr != null) {
        StatusMessageBox(
            tone = if (schoolErr.isOfflineRetryable) StatusTone.WARNING else StatusTone.DANGER,
            message = schoolErr.formattedMessage,
            icon = Icons.Rounded.ErrorOutline,
            cornerRadius = 16.dp,
            contentPadding = PaddingValues(12.dp),
            testTag = "school_lookup_error_box",
        )
        if (schoolErr.isOfflineRetryable) {
            OutlinedButton(
                onClick = onFindSchool,
                enabled = canSearch,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("school_lookup_retry_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(R.string.add_child_retry_button))
            }
        }
        if (schoolErr.suggestAdvancedToken) {
            OutlinedButton(
                onClick = onOpenAdvancedToken,
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("school_lookup_use_full_code_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Link,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(R.string.add_child_use_full_code_cta))
            }
        }
    }

    Button(
        onClick = onFindSchool,
        enabled = canSearch,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("find_school_button"),
    ) {
        if (state.isLookingUpSchool) {
            LogoLoadingInline(size = 20.dp)
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = stringResource(R.string.finding_school_loading))
        } else {
            Text(text = stringResource(R.string.find_school_button))
        }
    }

    TextButton(
        onClick = onOpenAdvancedToken,
        enabled = !isBusy,
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("add_child_advanced_toggle"),
    ) {
        Text(
            text = stringResource(R.string.add_child_advanced_toggle),
            textAlign = TextAlign.Center,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Step2ChildCodeContent(
    state: AddChildFlowUiState,
    isDemoSession: Boolean,
    isBusy: Boolean,
    onChangeSchool: () -> Unit,
    onChildCodeChange: (String) -> Unit,
    onSubmitChildCode: () -> Unit,
    onOpenAdvancedToken: () -> Unit,
) {
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current
    var clipboardEmptyHint by remember { mutableStateOf(false) }

    val confirmedSchool = state.confirmedSchool
    if (confirmedSchool != null) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("confirmed_school_banner"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.confirmed_school_chip_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                    TextButton(
                        onClick = onChangeSchool,
                        enabled = !isBusy,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("change_school_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = stringResource(R.string.change_school_button))
                    }
                }
                Text(
                    text = confirmedSchool.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.testTag("confirmed_school_name"),
                )
            }
        }
    }

    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.size(52.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Rounded.PersonAddAlt1,
                contentDescription = stringResource(R.string.enter_child_code_title),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(26.dp),
            )
        }
    }
    Text(
        text = stringResource(R.string.enter_child_code_title),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .semantics { heading() }
            .testTag("enter_child_code_heading"),
    )
    Text(
        text = stringResource(R.string.enter_child_code_subtitle),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )

    val resolved = ChildJoinTokenResolver.resolve(
        rawInput = state.childCodeInput,
        confirmedSchool = confirmedSchool,
        isDemoMode = isDemoSession,
    )
    val canSubmit = !isBusy &&
        state.cooldownRemainingMinutes <= 0 &&
        resolved is ResolvedChildJoinToken.Ready

    val localHint = when {
        state.cooldownRemainingMinutes > 0 ->
            stringResource(R.string.link_child_error_rate_limited, state.cooldownRemainingMinutes)
        clipboardEmptyHint -> stringResource(R.string.link_child_paste_empty)
        state.childCodeInput.isNotEmpty() && resolved is ResolvedChildJoinToken.AmbiguousCharacters ->
            stringResource(R.string.link_child_error_ambiguous)
        state.childCodeInput.isNotEmpty() && resolved is ResolvedChildJoinToken.SchoolMismatch ->
            stringResource(R.string.link_error_school_mismatch)
        else -> null
    }

    OutlinedTextField(
        value = state.childCodeInput,
        onValueChange = { raw ->
            clipboardEmptyHint = false
            onChildCodeChange(raw)
        },
        label = { Text(stringResource(R.string.child_code_label)) },
        supportingText = {
            Text(
                text = localHint ?: stringResource(R.string.child_code_helper),
                color = if (localHint != null) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        },
        isError = localHint != null || state.childError != null,
        singleLine = true,
        enabled = !isBusy,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Ascii,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(
            onDone = { if (canSubmit) onSubmitChildCode() },
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("child_code_input"),
    )

    val childErr = state.childError
    if (childErr != null) {
        StatusMessageBox(
            tone = if (childErr.isOfflineRetryable) StatusTone.WARNING else StatusTone.DANGER,
            message = childErr.formattedMessage,
            icon = Icons.Rounded.ErrorOutline,
            cornerRadius = 16.dp,
            contentPadding = PaddingValues(12.dp),
            testTag = "child_code_error_box",
        )
        if (childErr.isOfflineRetryable) {
            OutlinedButton(
                onClick = onSubmitChildCode,
                enabled = canSubmit,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("child_code_retry_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(R.string.add_child_retry_button))
            }
        }
    }

    OutlinedButton(
        onClick = {
            val clip = clipboardManager.getText()?.text.orEmpty()
            val normalized = ChildJoinTokenResolver.normalizeChildInput(clip)
            if (normalized.isBlank()) {
                clipboardEmptyHint = true
            } else {
                clipboardEmptyHint = false
                onChildCodeChange(normalized)
            }
        },
        enabled = !isBusy,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("child_code_paste_button"),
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
        onClick = onSubmitChildCode,
        enabled = canSubmit,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("child_code_submit_button"),
    ) {
        if (state.isSubmittingChild) {
            LogoLoadingInline(size = 20.dp)
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = stringResource(R.string.link_child_loading_message))
        } else {
            Text(text = stringResource(R.string.add_child_submit_button))
        }
    }

    TextButton(
        onClick = onOpenAdvancedToken,
        enabled = !isBusy,
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("add_child_advanced_toggle"),
    ) {
        Text(
            text = stringResource(R.string.add_child_advanced_toggle),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun AdvancedFullTokenContent(
    state: AddChildFlowUiState,
    isBusy: Boolean,
    onAdvancedTokenChange: (String) -> Unit,
    onSubmitAdvancedToken: () -> Unit,
    onBackToTwoStep: () -> Unit,
) {
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current
    var clipboardEmptyHint by remember { mutableStateOf(false) }

    val validation = LinkCodeValidator.validate(state.advancedTokenInput)
    val canSubmit = !isBusy &&
        state.cooldownRemainingMinutes <= 0 &&
        validation is LinkCodeValidator.ValidationResult.Valid

    val localHint = when {
        state.cooldownRemainingMinutes > 0 ->
            stringResource(R.string.link_child_error_rate_limited, state.cooldownRemainingMinutes)
        clipboardEmptyHint -> stringResource(R.string.link_child_paste_empty)
        state.advancedTokenInput.isNotEmpty() && validation is LinkCodeValidator.ValidationResult.BareLegacyCode ->
            stringResource(R.string.link_child_error_bare_legacy)
        state.advancedTokenInput.isNotEmpty() && validation is LinkCodeValidator.ValidationResult.AmbiguousCharacters ->
            stringResource(R.string.link_child_error_ambiguous)
        state.advancedTokenInput.isNotEmpty() && validation is LinkCodeValidator.ValidationResult.InvalidCharacters ->
            stringResource(R.string.link_child_error_invalid_format)
        else -> null
    }

    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.size(52.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Rounded.Link,
                contentDescription = stringResource(R.string.link_child_title),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(26.dp),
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
        value = state.advancedTokenInput,
        onValueChange = { raw ->
            clipboardEmptyHint = false
            onAdvancedTokenChange(raw)
        },
        label = { Text(stringResource(R.string.link_child_code_hint)) },
        supportingText = {
            Text(
                text = localHint ?: stringResource(R.string.link_child_helper_text),
                color = if (localHint != null) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        },
        isError = localHint != null || state.childError != null,
        singleLine = true,
        enabled = !isBusy,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Ascii,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(
            onDone = { if (canSubmit) onSubmitAdvancedToken() },
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("advanced_full_token_input"),
    )

    val err = state.childError
    if (err != null) {
        StatusMessageBox(
            tone = if (err.isOfflineRetryable) StatusTone.WARNING else StatusTone.DANGER,
            message = err.formattedMessage,
            icon = Icons.Rounded.ErrorOutline,
            cornerRadius = 16.dp,
            contentPadding = PaddingValues(12.dp),
            testTag = "advanced_error_box",
        )
    }

    OutlinedButton(
        onClick = {
            val clip = clipboardManager.getText()?.text.orEmpty()
            val normalized = LinkCodeValidator.normalizeInput(SchoolCodeNormalizer.foldTextForCodes(clip))
            if (normalized.isBlank()) {
                clipboardEmptyHint = true
            } else {
                clipboardEmptyHint = false
                onAdvancedTokenChange(normalized)
            }
        },
        enabled = !isBusy,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("advanced_paste_button"),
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
        onClick = onSubmitAdvancedToken,
        enabled = canSubmit,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("advanced_submit_button"),
    ) {
        if (state.isSubmittingChild) {
            LogoLoadingInline(size = 20.dp)
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = stringResource(R.string.link_child_loading_message))
        } else {
            Text(text = stringResource(R.string.add_child_submit_button))
        }
    }

    HorizontalDivider()
    TextButton(
        onClick = onBackToTwoStep,
        enabled = !isBusy,
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("add_child_back_to_steps_button"),
    ) {
        Text(
            text = stringResource(R.string.add_child_back_to_steps),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun TwoStepAddChildDialog(
    state: AddChildFlowUiState,
    isDemoSession: Boolean,
    onSchoolCodeChange: (String) -> Unit,
    onFindSchool: () -> Unit,
    onChangeSchool: () -> Unit,
    onChildCodeChange: (String) -> Unit,
    onSubmitChildCode: () -> Unit,
    onAdvancedTokenChange: (String) -> Unit,
    onSubmitAdvancedToken: () -> Unit,
    onOpenAdvancedToken: () -> Unit,
    onBackToTwoStep: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isBusy = state.isLookingUpSchool || state.isSubmittingChild
    Dialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = !isBusy,
            dismissOnClickOutside = !isBusy,
            decorFitsSystemWindows = true,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            TwoStepAddChildCard(
                state = state,
                isDemoSession = isDemoSession,
                onSchoolCodeChange = onSchoolCodeChange,
                onFindSchool = onFindSchool,
                onChangeSchool = onChangeSchool,
                onChildCodeChange = onChildCodeChange,
                onSubmitChildCode = onSubmitChildCode,
                onAdvancedTokenChange = onAdvancedTokenChange,
                onSubmitAdvancedToken = onSubmitAdvancedToken,
                onOpenAdvancedToken = onOpenAdvancedToken,
                onBackToTwoStep = onBackToTwoStep,
                cardTestTag = "two_step_add_child_dialog",
                onDismiss = onDismiss,
            )
        }
    }
}

@Composable
fun SchoolConfirmationDialog(
    school: SchoolOrgRecord,
    onConfirm: () -> Unit,
    onSearchAgain: () -> Unit,
) {
    Dialog(
        onDismissRequest = onSearchAgain,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            decorFitsSystemWindows = true,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("school_confirm_dialog"),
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
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.size(56.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Apartment,
                                contentDescription = school.name,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.school_confirm_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = school.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("school_confirm_name"),
                    )
                    StatusChip(
                        text = stringResource(R.string.school_confirm_code_format, school.code),
                        tone = StatusTone.INFO,
                        cornerRadius = 10.dp,
                        modifier = Modifier.testTag("school_confirm_code_chip"),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = onConfirm,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("school_confirm_yes_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.school_confirm_yes_button),
                            textAlign = TextAlign.Center,
                        )
                    }
                    OutlinedButton(
                        onClick = onSearchAgain,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("school_confirm_no_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.school_confirm_no_button),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}
