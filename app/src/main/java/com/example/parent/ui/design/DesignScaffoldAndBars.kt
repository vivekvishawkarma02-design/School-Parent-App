package com.example.parent.ui.design

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.parent.R
import com.example.parent.ui.theme.AppTopHeader
import com.example.parent.ui.theme.StatusMessageBox
import com.example.parent.ui.theme.StatusTone
import com.example.parent.ui.theme.rememberScrollBottomPadding
import com.example.parent.ui.theme.rememberStatusToneColors
import com.example.parent.ui.theme.systemBottomInsetPaddingIfNotConsumed
import com.example.parent.ui.theme.systemHorizontalCutoutPaddingIfNotConsumed

/**
 * Standard top bar built on [AppTopHeader].
 * Shows title and optional subtitle once, optional back button, and optional profile icon on the right.
 * Intentionally never renders a language toggle.
 */
@Composable
fun AppTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    reserveSubtitleSpace: Boolean = false,
    titleStyle: TextStyle = MaterialTheme.typography.titleLarge,
    isHeading: Boolean = true,
    onBackClick: (() -> Unit)? = null,
    backButtonTestTag: String? = null,
    titleTestTag: String? = null,
    subtitleTestTag: String? = null,
    showDemoBadge: Boolean = false,
    onProfileClick: (() -> Unit)? = null,
    profileButtonTestTag: String = "profile_settings_button",
    applySystemTopInsets: Boolean = true,
    excludeStartInset: Boolean = false,
    headerTestTag: String? = null,
    horizontalPadding: Dp = DesignTokens.Spacing.screenMargin,
) {
    AppTopHeader(
        title = title,
        modifier = modifier,
        subtitle = subtitle,
        reserveSubtitleSpace = reserveSubtitleSpace,
        titleStyle = titleStyle,
        isHeading = isHeading,
        onBackClick = onBackClick,
        backButtonTestTag = backButtonTestTag,
        titleTestTag = titleTestTag,
        subtitleTestTag = subtitleTestTag,
        showDemoBadge = showDemoBadge,
        onSettingsClick = onProfileClick,
        settingsButtonTestTag = profileButtonTestTag,
        applySystemTopInsets = applySystemTopInsets,
        excludeStartInset = excludeStartInset,
        headerTestTag = headerTestTag,
        horizontalPadding = horizontalPadding,
        topSpacingAfterInset = DesignTokens.Spacing.xs,
        bottomSpacing = DesignTokens.Spacing.xs,
    )
}

/**
 * Shared profile action button icon for custom header rows when needed.
 */
@Composable
fun ProfileActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Rounded.AccountCircle,
    testTag: String = "profile_settings_button",
) {
    IconButton(
        onClick = onClick,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = stringResource(R.string.cd_open_profile),
            tint = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/**
 * Lightweight screen container handling unconsumed horizontal/bottom/IME insets and providing
 * the unified bottom content clearance (`ad height + floating bar height + 16 dp`).
 */
@Composable
fun ScreenScaffold(
    modifier: Modifier = Modifier,
    applyImePadding: Boolean = false,
    extraBottomGap: Dp = DesignTokens.Spacing.md,
    content: @Composable BoxScope.(scrollBottomPadding: Dp) -> Unit,
) {
    val bottomPadding = rememberScrollBottomPadding(extraGap = extraBottomGap)
    val imeModifier = if (applyImePadding) {
        Modifier.windowInsetsPadding(WindowInsets.ime.only(WindowInsetsSides.Bottom))
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .systemHorizontalCutoutPaddingIfNotConsumed()
            .systemBottomInsetPaddingIfNotConsumed()
            .then(imeModifier),
    ) {
        content(bottomPadding)
    }
}

/**
 * Persistent calm offline banner telling the parent that last saved data is shown.
 */
@Composable
fun OfflineBanner(
    modifier: Modifier = Modifier,
    isOffline: Boolean = true,
    onRetry: (() -> Unit)? = null,
    testTag: String = "offline_cached_banner",
) {
    val titleRes = if (isOffline) {
        R.string.offline_cached_banner_title
    } else {
        R.string.cached_only_banner_title
    }
    val subtitleRes = if (isOffline) {
        R.string.offline_cached_banner_subtitle
    } else {
        R.string.cached_only_banner_subtitle
    }
    val toneColors = rememberStatusToneColors(StatusTone.WARNING)
    StatusMessageBox(
        tone = StatusTone.WARNING,
        title = stringResource(titleRes),
        message = stringResource(subtitleRes),
        icon = Icons.Rounded.CloudOff,
        iconContentDescription = stringResource(titleRes),
        cornerRadius = DesignTokens.Radius.card,
        contentPadding = PaddingValues(
            horizontal = DesignTokens.Spacing.md,
            vertical = DesignTokens.Spacing.sm,
        ),
        action = if (onRetry != null) {
            {
                AppTextButton(
                    text = stringResource(R.string.offline_banner_retry_button),
                    onClick = onRetry,
                    contentColor = toneColors.onContainerColor,
                    testTag = "${testTag}_retry",
                )
            }
        } else {
            null
        },
        testTag = testTag,
        modifier = modifier
            .fillMaxWidth()
            .semantics { heading() },
    )
}
