package com.example.parent.ui.theme

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.parent.R
import kotlinx.coroutines.delay

@Immutable
data class GlassCardSurfaceColors(
    val fillColor: Color,
    val borderColor: Color,
    val contentColor: Color,
)

@Composable
fun resolveLiquidGlassCardSurfaceColors(elevated: Boolean): GlassCardSurfaceColors {
    val glass = LocalGlassColors.current
    val supportsGlass = LocalGlassCapability.current.supportsLiquidGlass
    val fallbackFill = if (elevated) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val fallbackBorder = MaterialTheme.colorScheme.outlineVariant

    val fillColor = if (supportsGlass) {
        if (elevated) glass.cardElevatedFill else glass.cardFill
    } else {
        fallbackFill
    }
    val borderColor = if (supportsGlass) {
        if (glass.isDark) glass.borderTop else glass.borderBottom
    } else {
        fallbackBorder
    }
    return GlassCardSurfaceColors(
        fillColor = fillColor,
        borderColor = borderColor,
        contentColor = MaterialTheme.colorScheme.onSurface,
    )
}

/**
 * Ambient liquid glass backdrop with soft multi-orb radial gradients on capable devices,
 * falling back to a flat opaque background when glass capability is disabled.
 */
@Composable
fun LiquidGlassBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val bgColor = MaterialTheme.colorScheme.background
    val glass = LocalGlassColors.current
    val supportsGlass = LocalGlassCapability.current.supportsLiquidGlass

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor),
    ) {
        if (supportsGlass) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glass.orbPrimary, Color.Transparent),
                        center = Offset(size.width * 0.16f, size.height * 0.12f),
                        radius = size.maxDimension * 0.55f,
                    ),
                    center = Offset(size.width * 0.16f, size.height * 0.12f),
                    radius = size.maxDimension * 0.55f,
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glass.orbSecondary, Color.Transparent),
                        center = Offset(size.width * 0.88f, size.height * 0.34f),
                        radius = size.maxDimension * 0.48f,
                    ),
                    center = Offset(size.width * 0.88f, size.height * 0.34f),
                    radius = size.maxDimension * 0.48f,
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glass.orbTertiary, Color.Transparent),
                        center = Offset(size.width * 0.25f, size.height * 0.85f),
                        radius = size.maxDimension * 0.50f,
                    ),
                    center = Offset(size.width * 0.25f, size.height * 0.85f),
                    radius = size.maxDimension * 0.50f,
                )
            }
        }
        CompositionLocalProvider(
            LocalContentColor provides MaterialTheme.colorScheme.onBackground,
        ) {
            content()
        }
    }
}

/**
 * Clean frosted card with smooth uniform tint, crisp 1dp hairline border,
 * explicit [LocalContentColor] for guaranteed text contrast, and spring press-scale interaction
 * (respects reduce motion and GlassCapability solid opaque fallback).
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
 * Staggered gentle entrance animation for glass cards; instant when reduce motion is enabled.
 */
@Composable
fun StaggeredGlassEntrance(
    index: Int = 0,
    content: @Composable () -> Unit,
) {
    val reduceMotion = LocalReduceMotion.current
    if (reduceMotion) {
        content()
        return
    }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(index) {
        delay((index * 35L).coerceAtMost(200L))
        visible = true
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)) + slideInVertically(tween(240)) { it / 8 },
    ) {
        content()
    }
}

/**
 * Diagonal shimmering frosted placeholder block for loading states.
 */
@Composable
fun GlassShimmerBox(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp,
) {
    val glass = LocalGlassColors.current
    val reduceMotion = LocalReduceMotion.current
    val shape = RoundedCornerShape(cornerRadius)

    val brush = if (reduceMotion) {
        Brush.linearGradient(listOf(glass.shimmerBase, glass.shimmerBase))
    } else {
        val transition = rememberInfiniteTransition(label = "glass_shimmer")
        val offset by transition.animateFloat(
            initialValue = -300f,
            targetValue = 900f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1250, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "glass_shimmer_offset",
        )
        Brush.linearGradient(
            colors = listOf(glass.shimmerBase, glass.shimmerHighlight, glass.shimmerBase),
            start = Offset(offset, 0f),
            end = Offset(offset + 280f, 180f),
        )
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(brush = brush),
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
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                modifier = Modifier.size(58.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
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
    title: String = stringResource(
        if (isPermissionDenied) R.string.permission_denied_title else R.string.error_loading_title,
    ),
    subtitle: String = stringResource(
        if (isPermissionDenied) R.string.permission_denied_body else R.string.error_loading_subtitle,
    ),
) {
    LiquidGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag(cardTestTag),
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
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.size(56.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = title,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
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
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onRetry,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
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
        }
    }
}

@Composable
fun GlassAppUpdateRequiredCard(
    modifier: Modifier = Modifier,
) {
    LiquidGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("app_update_required_card"),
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
                color = MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier.size(58.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = stringResource(R.string.app_update_required_title),
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(30.dp),
                    )
                }
            }
            Text(
                text = stringResource(R.string.app_update_required_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.app_update_required_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * Small translucent badge marking demo content clearly without clutter.
 */
@Composable
fun DemoBadge(
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.92f),
        border = BorderStroke(
            width = 0.8.dp,
            color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f),
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.tertiary),
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = stringResource(R.string.demo_badge),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
