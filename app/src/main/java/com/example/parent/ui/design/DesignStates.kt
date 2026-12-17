package com.example.parent.ui.design

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.parent.R
import com.example.parent.ui.theme.GlassShimmerBox
import com.example.parent.ui.theme.StatusMessageBox
import com.example.parent.ui.theme.StatusTone
import com.example.parent.ui.theme.rememberStatusToneColors

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    actionTestTag: String? = null,
    testTag: String? = null,
) {
    val tone = rememberStatusToneColors(StatusTone.INFO)
    InfoCard(
        modifier = modifier,
        elevated = false,
        contentPadding = PaddingValues(DesignTokens.Spacing.lg),
        testTag = testTag,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm),
        ) {
            Surface(
                shape = CircleShape,
                color = tone.containerColor,
                border = BorderStroke(1.dp, tone.borderColor),
                modifier = Modifier.size(56.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tone.onContainerColor,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            if (!actionLabel.isNullOrBlank() && onActionClick != null) {
                Spacer(modifier = Modifier.height(DesignTokens.Spacing.xxs))
                PrimaryButton(
                    text = actionLabel,
                    onClick = onActionClick,
                    testTag = actionTestTag,
                )
            }
        }
    }
}

@Composable
fun ErrorState(
    title: String,
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    errorCode: String? = null,
    retryLabel: String = stringResource(R.string.retry_button),
    testTag: String? = null,
    retryTestTag: String? = null,
) {
    var showMoreInfo by rememberSaveable(errorCode) { mutableStateOf(false) }
    StatusMessageBox(
        tone = StatusTone.DANGER,
        title = title,
        message = message,
        icon = Icons.Rounded.ErrorOutline,
        cornerRadius = DesignTokens.Radius.card,
        contentPadding = PaddingValues(DesignTokens.Spacing.md),
        testTag = testTag,
        modifier = modifier,
        action = {
            Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)) {
                PrimaryButton(
                    text = retryLabel,
                    onClick = onRetry,
                    icon = Icons.Rounded.Refresh,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = retryTestTag,
                )
                if (!errorCode.isNullOrBlank()) {
                    AppTextButton(
                        text = stringResource(
                            if (showMoreInfo) R.string.ui_less_info else R.string.ui_more_info,
                        ),
                        onClick = { showMoreInfo = !showMoreInfo },
                        contentColor = MaterialTheme.colorScheme.error,
                    )
                    AnimatedVisibility(visible = showMoreInfo) {
                        Text(
                            text = errorCode,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
    )
}

@Composable
fun SkeletonBlock(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = DesignTokens.Radius.skeleton,
) {
    GlassShimmerBox(modifier = modifier, cornerRadius = cornerRadius)
}

@Composable
fun SkeletonCard(
    modifier: Modifier = Modifier,
    lines: Int = 3,
) {
    InfoCard(modifier = modifier, elevated = false) {
        SkeletonBlock(
            modifier = Modifier
                .fillMaxWidth(0.4f)
                .height(14.dp),
        )
        Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))
        SkeletonBlock(
            modifier = Modifier
                .fillMaxWidth(0.75f)
                .height(20.dp),
        )
        if (lines >= 3) {
            Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
            SkeletonBlock(
                modifier = Modifier
                    .fillMaxWidth(0.9f)
                    .height(14.dp),
            )
        }
    }
}
