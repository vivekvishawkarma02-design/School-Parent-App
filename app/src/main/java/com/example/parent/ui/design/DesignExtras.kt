package com.example.parent.ui.design

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.parent.R
import com.example.parent.data.DataErrorKind
import com.example.parent.ui.theme.StatusMessageBox
import com.example.parent.ui.theme.StatusTone

/**
 * Stacked [SkeletonCard] placeholder list for loading states across screens.
 */
@Composable
fun DesignLoadingSkeletonList(
    testTag: String,
    modifier: Modifier = Modifier,
    cardCount: Int = 3,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag),
        verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm),
    ) {
        repeat(cardCount) { idx ->
            SkeletonCard(lines = if (idx % 2 == 0) 3 else 2)
        }
    }
}

/**
 * Responsive label/value row that stacks vertically on narrow viewports or large font scales
 * so marks tables, receipt details, and metadata stay readable at 320 dp / 2.0x.
 */
@Composable
fun DesignKeyValueRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    valueFontWeight: FontWeight = FontWeight.SemiBold,
    stackThreshold: Dp = 320.dp,
    stackFontScale: Float = 1.5f,
    trailing: (@Composable () -> Unit)? = null,
    testTag: String? = null,
) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
    ) {
        val stack = maxWidth < stackThreshold || fontScale >= stackFontScale
        if (stack) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = DesignTokens.Spacing.xxs),
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!supportingText.isNullOrBlank()) {
                    Text(
                        text = supportingText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = value,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = valueFontWeight,
                        color = valueColor,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (trailing != null) {
                        trailing()
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = DesignTokens.Spacing.xxs),
                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!supportingText.isNullOrBlank()) {
                        Text(
                            text = supportingText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = valueFontWeight,
                    color = valueColor,
                    textAlign = TextAlign.End,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (trailing != null) {
                    trailing()
                }
            }
        }
    }
}


/**
 * Shared selectable toggle chip (48 dp minimum height) using [DesignTokens.Radius.button].
 */
@Composable
fun DesignSegmentButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    pillShape: Boolean = false,
) {
    FilledTonalButton(
        onClick = onClick,
        shape = RoundedCornerShape(if (pillShape) DesignTokens.Radius.chip else DesignTokens.Radius.card),
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        contentPadding = PaddingValues(
            horizontal = DesignTokens.Spacing.sm,
            vertical = DesignTokens.Spacing.xs,
        ),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            contentColor = if (selected) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        ),
        modifier = modifier
            .defaultMinSize(minWidth = DesignTokens.Touch.minTarget, minHeight = DesignTokens.Touch.minTarget)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * [ErrorState] adapter wired to [DataErrorKind] localized copy so every screen shows
 * consistent messages and a collapsible error code when available.
 */
@Composable
fun DesignDataErrorState(
    onRetry: () -> Unit,
    cardTestTag: String,
    retryTestTag: String,
    modifier: Modifier = Modifier,
    errorKind: DataErrorKind = DataErrorKind.GENERIC,
    isPermissionDenied: Boolean = false,
    errorCode: String? = null,
    onRelink: (() -> Unit)? = null,
) {
    val resolvedKind = if (isPermissionDenied && errorKind == DataErrorKind.GENERIC) {
        DataErrorKind.PERMISSION_DENIED
    } else {
        errorKind
    }
    val title = stringResource(
        when (resolvedKind) {
            DataErrorKind.PERMISSION_DENIED -> R.string.permission_denied_title
            DataErrorKind.MISSING_INDEX -> R.string.error_missing_index_title
            DataErrorKind.TIMEOUT_OR_OFFLINE -> R.string.error_timeout_offline_title
            DataErrorKind.NOT_CONFIGURED -> R.string.error_not_configured_title
            DataErrorKind.GENERIC -> R.string.error_loading_title
        },
    )
    val message = stringResource(
        when (resolvedKind) {
            DataErrorKind.PERMISSION_DENIED -> R.string.permission_denied_body
            DataErrorKind.MISSING_INDEX -> R.string.error_missing_index_body
            DataErrorKind.TIMEOUT_OR_OFFLINE -> R.string.error_timeout_offline_body
            DataErrorKind.NOT_CONFIGURED -> R.string.error_not_configured_body
            DataErrorKind.GENERIC -> R.string.error_loading_subtitle
        },
    )
    val useRelinkAction = resolvedKind == DataErrorKind.PERMISSION_DENIED && onRelink != null
    ErrorState(
        title = title,
        message = message,
        onRetry = if (useRelinkAction) onRelink else onRetry,
        errorCode = errorCode,
        retryLabel = if (useRelinkAction) {
            stringResource(R.string.child_unlinked_relink_button)
        } else {
            stringResource(R.string.retry_button)
        },
        testTag = cardTestTag,
        retryTestTag = retryTestTag,
        modifier = modifier,
    )
}

/**
 * Tokenized app-update-required warning card preserving `app_update_required_card`.
 */
@Composable
fun DesignUpdateRequiredCard(
    modifier: Modifier = Modifier,
) {
    StatusMessageBox(
        tone = StatusTone.WARNING,
        title = stringResource(R.string.app_update_required_title),
        message = stringResource(R.string.app_update_required_body),
        icon = Icons.Rounded.ErrorOutline,
        cornerRadius = DesignTokens.Radius.card,
        contentPadding = PaddingValues(DesignTokens.Spacing.md),
        testTag = "app_update_required_card",
        modifier = modifier,
    )
}
