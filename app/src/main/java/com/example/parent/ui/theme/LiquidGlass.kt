package com.example.parent.ui.theme

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.parent.R
import com.example.parent.data.DataErrorKind
import kotlinx.coroutines.delay

@Immutable
data class GlassCardSurfaceColors(
    val fillColor: Color,
    val borderColor: Color,
    val contentColor: Color,
)

@Composable
fun resolveLiquidGlassCardSurfaceColors(elevated: Boolean): GlassCardSurfaceColors {
    val fillColor = if (elevated) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    return GlassCardSurfaceColors(
        fillColor = fillColor,
        borderColor = MaterialTheme.colorScheme.outlineVariant,
        contentColor = MaterialTheme.colorScheme.onSurface,
    )
}

/**
 * Clean flat theme backdrop with zero radial orbs or banding/speckle.
 */
@Composable
fun LiquidGlassBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val bgColor = MaterialTheme.colorScheme.background

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor),
    ) {
        CompositionLocalProvider(
            LocalContentColor provides MaterialTheme.colorScheme.onBackground,
        ) {
            content()
        }
    }
}

/**
 * Clean card with a flat theme surface fill, crisp 1dp hairline border,
 * explicit [LocalContentColor] for guaranteed text contrast, and spring press-scale interaction
 * when clickable.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    elevated: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val reduceMotion = LocalReduceMotion.current
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val cardColors = resolveLiquidGlassCardSurfaceColors(elevated = elevated)

    val scale by animateFloatAsState(
        targetValue = if (!reduceMotion && onClick != null && isPressed) 0.982f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "glass_card_press_scale",
    )

    val clickModifier = if (onClick != null) {
        Modifier
            .minimumInteractiveComponentSize()
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick,
            )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(color = cardColors.fillColor, shape = shape)
            .border(width = 1.dp, color = cardColors.borderColor, shape = shape)
            .then(clickModifier)
            .padding(contentPadding),
    ) {
        CompositionLocalProvider(
            LocalContentColor provides cardColors.contentColor,
        ) {
            Column(content = content)
        }
    }
}

/**
 * Staggered gentle entrance animation for cards; instant when reduce motion or low-RAM mode is active.
 */
@Composable
fun StaggeredGlassEntrance(
    index: Int = 0,
    content: @Composable () -> Unit,
) {
    val skipMotion = com.example.parent.ui.design.rememberShouldSkipHeavyMotion()
    if (skipMotion) {
        content()
        return
    }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(index) {
        delay((index * 30L).coerceAtMost(150L))
        visible = true
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(
            tween(
                durationMillis = com.example.parent.ui.design.DesignTokens.Motion.TAB_SWITCH_MS,
                easing = com.example.parent.ui.design.DesignTokens.Motion.easing,
            ),
        ) + slideInVertically(
            tween(
                durationMillis = com.example.parent.ui.design.DesignTokens.Motion.SCREEN_TRANSITION_MS,
                easing = com.example.parent.ui.design.DesignTokens.Motion.easing,
            ),
        ) { it / 10 },
    ) {
        content()
    }
}

/**
 * Flat animated skeleton block with zero linear gradient banding/speckle.
 * Stays static when reduced-motion is enabled or on low-RAM devices.
 */
@Composable
fun GlassShimmerBox(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp,
) {
    val glass = LocalGlassColors.current
    val skipMotion = com.example.parent.ui.design.rememberShouldSkipHeavyMotion()
    val shape = RoundedCornerShape(cornerRadius)

    val fillColor = if (skipMotion) {
        glass.shimmerBase
    } else {
        val transition = rememberInfiniteTransition(label = "glass_shimmer")
        val animated by transition.animateColor(
            initialValue = glass.shimmerBase,
            targetValue = glass.shimmerHighlight,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = com.example.parent.ui.design.DesignTokens.Motion.SKELETON_PULSE_MS,
                    easing = LinearEasing,
                ),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "glass_shimmer_color",
        )
        animated
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(color = fillColor),
    )
}

@Composable
fun GlassSkeletonCard(
    modifier: Modifier = Modifier,
    lines: Int = 3,
) {
    LiquidGlassCard(
        modifier = modifier.fillMaxWidth(),
        elevated = false,
        cornerRadius = 24.dp,
    ) {
        GlassShimmerBox(
            modifier = Modifier
                .fillMaxWidth(0.42f)
                .height(14.dp),
            cornerRadius = 8.dp,
        )
        Spacer(modifier = Modifier.height(12.dp))
        GlassShimmerBox(
            modifier = Modifier
                .fillMaxWidth(0.78f)
                .height(22.dp),
            cornerRadius = 10.dp,
        )
        if (lines >= 3) {
            Spacer(modifier = Modifier.height(10.dp))
            GlassShimmerBox(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .height(14.dp),
                cornerRadius = 8.dp,
            )
        }
    }
}

@Composable
fun GlassLoadingStateList(
    testTag: String,
    cardCount: Int = 4,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        repeat(cardCount) { idx ->
            GlassSkeletonCard(lines = if (idx % 2 == 0) 3 else 2)
        }
    }
}

@Composable
fun GlassEmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val iconTone = rememberStatusToneColors(StatusTone.INFO)
    LiquidGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag),
        elevated = true,
        cornerRadius = 26.dp,
        contentPadding = PaddingValues(24.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = iconTone.containerColor,
                border = BorderStroke(1.dp, iconTone.borderColor),
                modifier = Modifier.size(58.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = iconTone.onContainerColor,
                        modifier = Modifier.size(30.dp),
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
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun GlassErrorStateCard(
    onRetry: () -> Unit,
    cardTestTag: String,
    retryTestTag: String,
    modifier: Modifier = Modifier,
    isPermissionDenied: Boolean = false,
    errorKind: DataErrorKind = if (isPermissionDenied) {
        DataErrorKind.PERMISSION_DENIED
    } else {
        DataErrorKind.GENERIC
    },
    title: String = stringResource(
        when (errorKind) {
            DataErrorKind.PERMISSION_DENIED -> R.string.permission_denied_title
            DataErrorKind.MISSING_INDEX -> R.string.error_missing_index_title
            DataErrorKind.TIMEOUT_OR_OFFLINE -> R.string.error_timeout_offline_title
            DataErrorKind.NOT_CONFIGURED -> R.string.error_not_configured_title
            DataErrorKind.GENERIC -> R.string.error_loading_title
        },
    ),
    subtitle: String = stringResource(
        when (errorKind) {
            DataErrorKind.PERMISSION_DENIED -> R.string.permission_denied_body
            DataErrorKind.MISSING_INDEX -> R.string.error_missing_index_body
            DataErrorKind.TIMEOUT_OR_OFFLINE -> R.string.error_timeout_offline_body
            DataErrorKind.NOT_CONFIGURED -> R.string.error_not_configured_body
            DataErrorKind.GENERIC -> R.string.error_loading_subtitle
        },
    ),
) {
    val toneColors = rememberStatusToneColors(StatusTone.DANGER)
    StatusMessageBox(
        tone = StatusTone.DANGER,
        title = title,
        message = subtitle,
        icon = Icons.Rounded.ErrorOutline,
        cornerRadius = 24.dp,
        contentPadding = PaddingValues(20.dp),
        testTag = cardTestTag,
        modifier = modifier,
        action = {
            Button(
                onClick = onRetry,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = toneColors.onContainerColor,
                    contentColor = toneColors.containerColor,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag(retryTestTag),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(R.string.retry_button))
            }
        },
    )
}

@Composable
fun GlassAppUpdateRequiredCard(
    modifier: Modifier = Modifier,
) {
    StatusMessageBox(
        tone = StatusTone.WARNING,
        title = stringResource(R.string.app_update_required_title),
        message = stringResource(R.string.app_update_required_body),
        icon = Icons.Rounded.ErrorOutline,
        cornerRadius = 24.dp,
        contentPadding = PaddingValues(20.dp),
        testTag = "app_update_required_card",
        modifier = modifier,
    )
}

/**
 * Compact badge marking demo content clearly with paired high-contrast colors.
 */
@Composable
fun DemoBadge(
    modifier: Modifier = Modifier,
) {
    StatusChip(
        text = stringResource(R.string.demo_badge),
        tone = StatusTone.WARNING,
        leadingDot = true,
        cornerRadius = 50.dp,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 3.dp),
        textStyle = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        modifier = modifier,
    )
}
