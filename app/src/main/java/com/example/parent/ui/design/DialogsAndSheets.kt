package com.example.parent.ui.design

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.parent.BuildConfig
import com.example.parent.R
import com.example.parent.ui.theme.rememberSafeDrawingWindowInsets

/**
 * Tracks whether composition is already inside a dialog/sheet body vertical scroller.
 */
val LocalInsideDialogBodyScroller = compositionLocalOf { false }

/**
 * Debug-time guard failing fast when a vertical scroller is nested inside a dialog body scroller.
 */
fun assertNotNestedDialogScroller(
    alreadyInsideScroller: Boolean,
    inDebug: Boolean = BuildConfig.DEBUG,
) {
    if (alreadyInsideScroller && inDebug) {
        error("Nested vertical scroller detected inside a dialog or modal sheet body. Use one scroller only.")
    }
}

/**
 * Marks a scrollable body inside a dialog or modal sheet and guards against accidental nesting.
 */
@Composable
fun DialogBodyScrollContainer(
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit,
) {
    assertNotNestedDialogScroller(LocalInsideDialogBodyScroller.current)
    CompositionLocalProvider(LocalInsideDialogBodyScroller provides true) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .verticalScroll(scrollState),
            content = content,
        )
    }
}

/**
 * Single-surface container shared by short dialogs (28 dp radius, 0 elevation, no border,
 * max width 560 dp, 24 dp side margins, plain transparent action row directly on the surface).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShortDialogSurface(
    title: String?,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    titleTestTag: String? = null,
    actionRowTestTag: String = "short_dialog_action_row",
    actions: (@Composable RowScope.() -> Unit)? = null,
    body: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(DesignTokens.Radius.dialog),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = DesignTokens.Elevation.none,
        shadowElevation = DesignTokens.Elevation.none,
        border = null,
        modifier = modifier
            .widthIn(max = DesignTokens.Touch.dialogMaxWidth)
            .fillMaxWidth()
            .pointerInput(Unit) { detectTapGestures {} }
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
    ) {
        DialogBodyScrollContainer(
            modifier = Modifier
                .fillMaxWidth()
                .padding(DesignTokens.Spacing.lg),
        ) {
            if (!title.isNullOrBlank()) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .semantics { heading() }
                        .then(if (titleTestTag != null) Modifier.testTag(titleTestTag) else Modifier),
                )
                Spacer(modifier = Modifier.height(DesignTokens.Spacing.md))
            }
            body()
            if (actions != null) {
                Spacer(modifier = Modifier.height(DesignTokens.Spacing.lg))
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(actionRowTestTag),
                    horizontalArrangement = Arrangement.spacedBy(
                        space = DesignTokens.Touch.buttonGap,
                        alignment = Alignment.End,
                    ),
                    verticalArrangement = Arrangement.spacedBy(DesignTokens.Touch.buttonGap),
                ) {
                    actions()
                }
            }
        }
    }
}

/**
 * Short modal dialog with standard ~40% black dim scrim, single 28 dp surface,
 * and plain right-aligned actions directly on the surface.
 */
@Composable
fun ShortDialog(
    onDismissRequest: () -> Unit,
    title: String?,
    modifier: Modifier = Modifier,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    testTag: String? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
    body: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            dismissOnBackPress = dismissOnBackPress,
            dismissOnClickOutside = dismissOnClickOutside,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = true,
        ),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(DesignTokens.Semantic.dialogScrim)
                    .clickable(
                        enabled = dismissOnClickOutside,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismissRequest,
                    ),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(rememberSafeDrawingWindowInsets())
                    .padding(
                        horizontal = DesignTokens.Touch.dialogSideMargin,
                        vertical = DesignTokens.Spacing.lg,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                ShortDialogSurface(
                    title = title,
                    modifier = modifier,
                    testTag = testTag,
                    actions = actions,
                    body = body,
                )
            }
        }
    }
}

/**
 * Standard single-surface confirmation dialog.
 * Executes [onConfirm] FIRST and [onDismiss] AFTER (when [dismissAfterConfirm] is true).
 */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    cancelLabel: String = stringResource(R.string.cancel_label),
    isDestructive: Boolean = false,
    confirmEnabled: Boolean = true,
    dismissEnabled: Boolean = true,
    dismissAfterConfirm: Boolean = true,
    dialogTestTag: String = "confirm_dialog",
    messageTestTag: String? = null,
    confirmTestTag: String = "confirm_dialog_accept",
    cancelTestTag: String = "confirm_dialog_cancel",
) {
    ShortDialog(
        onDismissRequest = { if (dismissEnabled) onDismiss() },
        title = title,
        modifier = modifier,
        dismissOnBackPress = dismissEnabled,
        dismissOnClickOutside = dismissEnabled,
        testTag = dialogTestTag,
        actions = {
            AppTextButton(
                text = cancelLabel,
                onClick = { if (dismissEnabled) onDismiss() },
                enabled = dismissEnabled,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                testTag = cancelTestTag,
            )
            AppTextButton(
                text = confirmLabel,
                onClick = {
                    onConfirm()
                    if (dismissAfterConfirm) {
                        onDismiss()
                    }
                },
                enabled = confirmEnabled,
                contentColor = if (isDestructive) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                },
                testTag = confirmTestTag,
            )
        },
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = if (messageTestTag != null) Modifier.testTag(messageTestTag) else Modifier,
        )
    }
}
