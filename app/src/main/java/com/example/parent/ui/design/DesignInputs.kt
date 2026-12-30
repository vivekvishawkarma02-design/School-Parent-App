package com.example.parent.ui.design

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.parent.R
import com.example.parent.ui.theme.ChildAvatarImage
import com.example.parent.ui.theme.ParentDisplayFormatters

/**
 * Circular avatar reusing [ChildAvatarImage] when an HTTPS photo exists, with a crisp initials
 * fallback otherwise (or standard icon when [name] is blank).
 */
@Composable
fun AppAvatar(
    name: String,
    photoUrl: String?,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    testTag: String = "app_avatar",
) {
    val cleanUrl = photoUrl?.trim()?.takeIf { it.startsWith("https://", ignoreCase = true) }
    if (cleanUrl != null) {
        ChildAvatarImage(
            photoUrl = cleanUrl,
            contentDescription = contentDescription,
            size = size,
            testTag = testTag,
            modifier = modifier,
        )
        return
    }
    val initials = remember(name) { extractInitials(name) }
    if (initials.isBlank()) {
        ChildAvatarImage(
            photoUrl = null,
            contentDescription = contentDescription,
            size = size,
            testTag = testTag,
            modifier = modifier,
        )
        return
    }
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = modifier
            .size(size)
            .testTag(testTag),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = initials,
                style = if (size >= 48.dp) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1,
            )
        }
    }
}

internal fun extractInitials(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (parts.isEmpty()) return ""
    val first = firstGraphemeCluster(parts.first())
    val second = if (parts.size > 1) firstGraphemeCluster(parts.last()) else ""
    return (first + second).uppercase(java.util.Locale.ROOT)
}

private fun firstGraphemeCluster(word: String): String {
    if (word.isEmpty()) return ""
    val len = word.length
    var i = Character.charCount(word.codePointAt(0))
    while (i < len) {
        val cp = word.codePointAt(i)
        val type = Character.getType(cp).toByte()
        if (type == Character.NON_SPACING_MARK ||
            type == Character.COMBINING_SPACING_MARK ||
            type == Character.ENCLOSING_MARK ||
            cp == 0x200D || cp == 0x200C
        ) {
            i += Character.charCount(cp)
        } else {
            break
        }
    }
    return word.substring(0, i)
}

/**
 * Coordinates moving keyboard focus to the first invalid [FormField] in submission order.
 */
class FormValidationCoordinator {
    private val fields = linkedMapOf<String, FocusRequester>()

    fun requesterFor(key: String): FocusRequester =
        fields.getOrPut(key) { FocusRequester() }

    fun focusFirstInvalid(errorsByKey: Map<String, String?>): Boolean {
        for ((key, requester) in fields) {
            if (!errorsByKey[key].isNullOrBlank()) {
                runCatching { requester.requestFocus() }
                return true
            }
        }
        return false
    }
}

@Composable
fun rememberFormValidationCoordinator(): FormValidationCoordinator =
    remember { FormValidationCoordinator() }

@Composable
fun FormField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    helperText: String? = null,
    errorText: String? = null,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    singleLine: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    focusRequester: FocusRequester? = null,
    testTag: String? = null,
    supportingTextTestTag: String? = null,
) {
    val isError = !errorText.isNullOrBlank()
    val supportingModifier = if (supportingTextTestTag != null) {
        Modifier.testTag(supportingTextTestTag)
    } else {
        Modifier
    }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        supportingText = when {
            isError -> ({
                Text(
                    text = errorText.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = supportingModifier,
                )
            })
            !helperText.isNullOrBlank() -> ({
                Text(
                    text = helperText,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = supportingModifier,
                )
            })
            else -> null
        },
        isError = isError,
        enabled = enabled,
        readOnly = readOnly,
        singleLine = singleLine,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        shape = RoundedCornerShape(DesignTokens.Radius.input),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        modifier = modifier
            .fillMaxWidth()
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .then(if (isError) Modifier.semantics { error(errorText.orEmpty()) } else Modifier)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
    )
}

/**
 * Date picker form field backed by Material 3 [DatePickerDialog] displaying localized IST text.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalizedDatePickerField(
    label: String,
    selectedEpochMs: Long?,
    onDateSelected: (Long) -> Unit,
    isHindi: Boolean,
    modifier: Modifier = Modifier,
    errorText: String? = null,
    enabled: Boolean = true,
    testTag: String = "localized_date_picker_field",
) {
    var showPicker by rememberSaveable { mutableStateOf(false) }
    val displayValue = remember(selectedEpochMs, isHindi) {
        selectedEpochMs?.let { ParentDisplayFormatters.formatDateMs(it, isHindi = isHindi) }.orEmpty()
    }
    Box(modifier = modifier.fillMaxWidth()) {
        FormField(
            value = displayValue,
            onValueChange = {},
            label = label,
            placeholder = stringResource(R.string.ui_select_date_placeholder),
            errorText = errorText,
            enabled = enabled,
            readOnly = true,
            trailingIcon = {
                Icon(
                    imageVector = Icons.Rounded.CalendarToday,
                    contentDescription = label,
                )
            },
            testTag = testTag,
        )
        if (enabled) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clickable(onClick = { showPicker = true }),
            )
        }
    }

    if (showPicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = selectedEpochMs)
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                AppTextButton(
                    text = stringResource(R.string.ok_label),
                    onClick = {
                        val picked = pickerState.selectedDateMillis
                        if (picked != null) {
                            onDateSelected(picked)
                        }
                        showPicker = false
                    },
                    testTag = "${testTag}_confirm",
                )
            },
            dismissButton = {
                AppTextButton(
                    text = stringResource(R.string.cancel_label),
                    onClick = { showPicker = false },
                    testTag = "${testTag}_cancel",
                )
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}
