package com.example.parent.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.parent.R

/**
 * Container for system bar and display cutout [WindowInsets].
 * When [LocalOverrideWindowInsets] is null (all production launches), official
 * Compose [WindowInsets.statusBars], [WindowInsets.displayCutout], and
 * [WindowInsets.navigationBars] are used directly.
 */
data class AppWindowInsets(
    val statusBars: WindowInsets = WindowInsets(0, 0, 0, 0),
    val displayCutout: WindowInsets = WindowInsets(0, 0, 0, 0),
    val navigationBars: WindowInsets = WindowInsets(0, 0, 0, 0),
)

val LocalOverrideWindowInsets = staticCompositionLocalOf<AppWindowInsets?> { null }

/**
 * Tracks whether top/horizontal/bottom system insets were already applied by a parent
 * container (e.g. [com.example.parent.ui.navigation.SchoolParentApp] shell) so child
 * screens neither overlap system bars standalone nor double-pad inside the shell.
 */
val LocalTopInsetsConsumed = compositionLocalOf { false }
val LocalHorizontalInsetsConsumed = compositionLocalOf { false }
val LocalBottomInsetsConsumed = compositionLocalOf { false }

@Composable
fun ProvideOverrideWindowInsets(
    statusBars: WindowInsets = WindowInsets(0, 0, 0, 0),
    displayCutout: WindowInsets = WindowInsets(0, 0, 0, 0),
    navigationBars: WindowInsets = WindowInsets(0, 0, 0, 0),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalOverrideWindowInsets provides AppWindowInsets(
            statusBars = statusBars,
            displayCutout = displayCutout,
            navigationBars = navigationBars,
        ),
        content = content,
    )
}

@Composable
fun rememberStatusAndCutoutTopInsets(excludeStart: Boolean = false): WindowInsets {
    val override = LocalOverrideWindowInsets.current
    val status = override?.statusBars ?: WindowInsets.statusBars
    val cutout = override?.displayCutout ?: WindowInsets.displayCutout
    val sides = if (excludeStart) {
        WindowInsetsSides.Top + WindowInsetsSides.End
    } else {
        WindowInsetsSides.Top + WindowInsetsSides.Horizontal
    }
    return status.union(cutout).only(sides)
}

@Composable
fun rememberNavigationAndCutoutBottomInsets(excludeStart: Boolean = false): WindowInsets {
    val override = LocalOverrideWindowInsets.current
    val nav = override?.navigationBars ?: WindowInsets.navigationBars
    val cutout = override?.displayCutout ?: WindowInsets.displayCutout
    val sides = if (excludeStart) {
        WindowInsetsSides.Bottom + WindowInsetsSides.End
    } else {
        WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal
    }
    return nav.union(cutout).only(sides)
}

@Composable
fun rememberHorizontalCutoutInsets(excludeStart: Boolean = false): WindowInsets {
    val override = LocalOverrideWindowInsets.current
    val cutout = override?.displayCutout ?: WindowInsets.displayCutout
    val sides = if (excludeStart) WindowInsetsSides.End else WindowInsetsSides.Horizontal
    return cutout.only(sides)
}

@Composable
fun rememberSafeDrawingWindowInsets(excludeStart: Boolean = false): WindowInsets {
    val override = LocalOverrideWindowInsets.current
    val combined = if (override == null) {
        WindowInsets.safeDrawing
    } else {
        override.statusBars
            .union(override.displayCutout)
            .union(override.navigationBars)
    }
    return if (excludeStart) {
        combined.only(WindowInsetsSides.Vertical + WindowInsetsSides.End)
    } else {
        combined
    }
}

fun Modifier.systemHorizontalCutoutPaddingIfNotConsumed(): Modifier = composed {
    if (LocalHorizontalInsetsConsumed.current) {
        this
    } else {
        this.windowInsetsPadding(rememberHorizontalCutoutInsets())
    }
}

fun Modifier.systemBottomInsetPaddingIfNotConsumed(): Modifier = composed {
    if (LocalBottomInsetsConsumed.current) {
        this
    } else {
        this.windowInsetsPadding(
            rememberNavigationAndCutoutBottomInsets().only(WindowInsetsSides.Bottom),
        )
    }
}

/**
 * Non-interactive translucent scrim placed at the top edge above scrolled screen content and
 * below system status-bar icons so scrolling content fades cleanly under the status bar.
 */
@Composable
fun TopStatusBarScrim(
    modifier: Modifier = Modifier,
    extraFadeDp: Dp = 16.dp,
    scrimAlpha: Float = 0.85f,
) {
    val density = LocalDensity.current
    val topInsetPx = rememberStatusAndCutoutTopInsets(excludeStart = false).getTop(density)
    val topInsetDp = with(density) { topInsetPx.toDp() }
    val totalHeight = topInsetDp + extraFadeDp
    val bgColor = MaterialTheme.colorScheme.background

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(totalHeight)
            .background(color = bgColor.copy(alpha = scrimAlpha))
            .clearAndSetSemantics { this.testTag = "top_status_bar_scrim" },
    )
}

/**
 * Shared responsive header used across the main portal shell and sub-screens.
 * Ensures titles, optional child subtitle, leading back button, optional demo badge,
 * and settings gear button sit strictly below system status bar + display cutout insets,
 * with >= 48dp touch targets and clean multi-line wrapping at 320dp / 1.3x font scale.
 */
@Composable
fun AppTopHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    reserveSubtitleSpace: Boolean = false,
    titleStyle: TextStyle = MaterialTheme.typography.titleLarge,
    titleColor: Color = MaterialTheme.colorScheme.onBackground,
    isHeading: Boolean = true,
    onBackClick: (() -> Unit)? = null,
    backButtonTestTag: String? = null,
    titleTestTag: String? = null,
    subtitleTestTag: String? = null,
    showDemoBadge: Boolean = false,
    onSettingsClick: (() -> Unit)? = null,
    settingsButtonTestTag: String = "profile_settings_button",
    settingsIcon: ImageVector = Icons.Rounded.AccountCircle,
    applySystemTopInsets: Boolean = false,
    excludeStartInset: Boolean = false,
    headerTestTag: String? = null,
    horizontalPadding: Dp = 16.dp,
    topSpacingAfterInset: Dp = 8.dp,
    bottomSpacing: Dp = 8.dp,
) {
    val glass = LocalGlassColors.current
    val archSpec = LocalParentPatternArchSpec.current
    val archPalette = LocalParentPatternPalette.current
    val supportsGlass = LocalGlassCapability.current.supportsLiquidGlass
    val applyTop = applySystemTopInsets && !LocalTopInsetsConsumed.current
    val topInsets = if (applyTop) {
        rememberStatusAndCutoutTopInsets(excludeStart = excludeStartInset)
    } else {
        WindowInsets(0, 0, 0, 0)
    }
    val headerBg = if (archSpec.supportsLiquidGlass && supportsGlass) {
        archPalette.navBg.copy(alpha = 0.88f)
    } else {
        archPalette.navBg
    }

    val headerModifier = modifier
        .fillMaxWidth()
        .background(headerBg)
        .parentTopBarChrome(archSpec, archPalette)
        .windowInsetsPadding(topInsets)
        .then(if (headerTestTag != null) Modifier.testTag(headerTestTag) else Modifier)
        .padding(
            start = horizontalPadding,
            end = horizontalPadding,
            top = topSpacingAfterInset,
            bottom = bottomSpacing,
        )

    Row(
        modifier = headerModifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBackClick != null) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .then(if (backButtonTestTag != null) Modifier.testTag(backButtonTestTag) else Modifier),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = titleStyle,
                fontWeight = FontWeight.Bold,
                color = titleColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .then(if (isHeading) Modifier.semantics { heading() } else Modifier)
                    .then(if (titleTestTag != null) Modifier.testTag(titleTestTag) else Modifier),
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .then(if (subtitleTestTag != null) Modifier.testTag(subtitleTestTag) else Modifier),
                )
            } else if (reserveSubtitleSpace) {
                Text(
                    text = " ",
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    modifier = Modifier
                        .alpha(0f)
                        .clearAndSetSemantics {},
                )
            }
        }

        if (showDemoBadge) {
            DemoBadge()
        }

        if (onSettingsClick != null) {
            val buttonBg = if (supportsGlass) {
                glass.cardElevatedFill
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            }
            val buttonBorder = if (supportsGlass) {
                if (glass.isDark) glass.borderTop else glass.borderBottom
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
            IconButton(
                onClick = onSettingsClick,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(buttonBg)
                    .border(width = 1.dp, color = buttonBorder, shape = CircleShape)
                    .testTag(settingsButtonTestTag),
            ) {
                Icon(
                    imageVector = settingsIcon,
                    contentDescription = stringResource(R.string.cd_open_profile),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
