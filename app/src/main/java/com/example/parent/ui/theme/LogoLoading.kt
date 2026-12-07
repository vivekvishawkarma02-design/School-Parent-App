package com.example.parent.ui.theme

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.parent.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Observes whether the current lifecycle owner is at least RESUMED so animated loading
 * transitions pause cleanly in the background without burning CPU/battery.
 */
@Composable
fun rememberIsLifecycleResumed(): Boolean {
    val lifecycleOwner = LocalLifecycleOwner.current
    var isResumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { owner, _ ->
            isResumed = owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    return isResumed
}

/**
 * Branded animated school-parent emblem surrounded by a circular progress arc.
 *
 * Uses a clean vector Canvas mark (because `ic_launcher_foreground.xml` wraps a raster JPG
 * with an opaque baked backdrop) styled natively in the active Material 3 color scheme.
 *
 * - Supports determinate (`progress` in `0f..1f`) and indeterminate ring modes.
 * - Gentle breathing scale via `graphicsLayer` (no per-frame layout recomposition) + optional soft sheen.
 * - Automatically pauses animations when lifecycle leaves RESUMED.
 * - Falls back to a static logo with zero shimmer/bounce when `LocalReduceMotion` or
 *   low-RAM/pre-Android 12 `LocalGlassCapability` fallback is active.
 */
@Composable
fun LogoLoadingMark(
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    progress: Float? = null,
    ringColor: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = ringColor.copy(alpha = 0.16f),
    emblemColor: Color = ringColor,
    secondaryEmblemColor: Color = MaterialTheme.colorScheme.secondary,
    contentDescription: String? = stringResource(R.string.cd_loading),
) {
    val reduceMotion = LocalReduceMotion.current
    val supportsGlass = LocalGlassCapability.current.supportsLiquidGlass
    val isResumed = rememberIsLifecycleResumed()

    val allowRichMotion = !reduceMotion && supportsGlass && isResumed
    val allowMinimalMotion = !reduceMotion && !supportsGlass && isResumed

    val clampedProgress = progress?.coerceIn(0f, 1f)

    var breathScale = 1f
    var sweepStartDeg = -90f
    var indeterminateSweep = 120f
    var shimmerPhase = -1f
    var fallbackAlpha = 1f

    if (allowRichMotion) {
        val transition = rememberInfiniteTransition(label = "logo_loading_rich")
        val breath by transition.animateFloat(
            initialValue = 0.94f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1050, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "logo_breath_scale",
        )
        val rotation by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1250, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "logo_ring_rotation",
        )
        val sheen by transition.animateFloat(
            initialValue = -0.35f,
            targetValue = 1.35f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "logo_soft_shimmer",
        )
        breathScale = breath
        sweepStartDeg = rotation - 90f
        indeterminateSweep = 115f
        shimmerPhase = sheen
    } else if (allowMinimalMotion && clampedProgress == null) {
        // Low-RAM / older Android fallback: no shimmer, no bounce scale — simple gentle opacity pulse + arc
        val transition = rememberInfiniteTransition(label = "logo_loading_fallback")
        val pulse by transition.animateFloat(
            initialValue = 0.58f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "logo_fallback_pulse",
        )
        fallbackAlpha = pulse
    }

    val semanticsModifier = if (contentDescription != null) {
        Modifier.semantics {
            this.contentDescription = contentDescription
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .size(size)
            .then(semanticsModifier)
            .graphicsLayer {
                scaleX = breathScale
                scaleY = breathScale
                alpha = fallbackAlpha
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = (this.size.minDimension * 0.085f).coerceIn(2.dp.toPx(), 4.5.dp.toPx())
            val arcInset = strokePx * 0.7f
            val arcSize = Size(
                width = (this.size.width - arcInset * 2f).coerceAtLeast(1f),
                height = (this.size.height - arcInset * 2f).coerceAtLeast(1f),
            )
            val arcTopLeft = Offset(arcInset, arcInset)

            // Outer circular track
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )

            // Active circular arc (determinate or spinning indeterminate)
            if (clampedProgress != null) {
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = clampedProgress * 360f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            } else {
                drawArc(
                    color = ringColor,
                    startAngle = sweepStartDeg,
                    sweepAngle = indeterminateSweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }

            // Inner school-parent mark: clean rounded shield + parent & child emblem
            val w = this.size.width
            val h = this.size.height
            val cx = w * 0.5f
            val cy = h * 0.5f

            // Subtle tinted inner disc
            drawCircle(
                color = ringColor.copy(alpha = 0.09f),
                radius = (this.size.minDimension * 0.34f),
                center = Offset(cx, cy),
            )

            // Parent head + shoulder arch (left-center)
            val parentHeadR = w * 0.072f
            drawCircle(
                color = emblemColor,
                radius = parentHeadR,
                center = Offset(cx - w * 0.075f, cy - h * 0.085f),
            )
            val parentArch = Path().apply {
                moveTo(cx - w * 0.19f, cy + h * 0.15f)
                quadraticTo(
                    cx - w * 0.08f,
                    cy - h * 0.01f,
                    cx + w * 0.03f,
                    cy + h * 0.15f,
                )
            }
            drawPath(
                path = parentArch,
                color = emblemColor,
                style = Stroke(width = (w * 0.065f).coerceAtLeast(1.8.dp.toPx()), cap = StrokeCap.Round),
            )

            // Child head + shoulder arch (right-lower)
            val childHeadR = w * 0.056f
            drawCircle(
                color = secondaryEmblemColor,
                radius = childHeadR,
                center = Offset(cx + w * 0.105f, cy - h * 0.025f),
            )
            val childArch = Path().apply {
                moveTo(cx + w * 0.015f, cy + h * 0.16f)
                quadraticTo(
                    cx + w * 0.105f,
                    cy + h * 0.03f,
                    cx + w * 0.195f,
                    cy + h * 0.16f,
                )
            }
            drawPath(
                path = childArch,
                color = secondaryEmblemColor,
                style = Stroke(width = (w * 0.056f).coerceAtLeast(1.6.dp.toPx()), cap = StrokeCap.Round),
            )

            // Soft sheen sweep across emblem every ~1.5s (only on rich glass + motion enabled + resumed)
            if (allowRichMotion && shimmerPhase in 0f..1f) {
                val sheenX = w * shimmerPhase
                val sheenBrush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = 0.24f),
                        Color.Transparent,
                    ),
                    start = Offset(sheenX - w * 0.28f, 0f),
                    end = Offset(sheenX + w * 0.28f, h),
                )
                drawRoundRect(
                    brush = sheenBrush,
                    topLeft = Offset(cx - w * 0.30f, cy - h * 0.30f),
                    size = Size(w * 0.60f, h * 0.60f),
                    cornerRadius = CornerRadius(w * 0.30f, w * 0.30f),
                )
            }

            // Small leading orb dot on spinning arc when indeterminate and rich motion active
            if (allowRichMotion && clampedProgress == null) {
                val leadRad = ((sweepStartDeg + indeterminateSweep) * PI / 180.0).toFloat()
                val arcR = arcSize.width / 2f
                val dotX = cx + arcR * cos(leadRad)
                val dotY = cy + arcR * sin(leadRad)
                drawCircle(
                    color = ringColor,
                    radius = strokePx * 0.52f,
                    center = Offset(dotX, dotY),
                )
            }
        }
    }
}

/**
 * Compact branded spinner for inline placements (e.g. Sign-In button or Splash card).
 * Preserves button dimensions and >= 48dp outer touch targets cleanly.
 */
@Composable
fun LogoLoadingInline(
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    progress: Float? = null,
    ringColor: Color = LocalContentColor.current,
    emblemColor: Color = ringColor,
    secondaryEmblemColor: Color = ringColor.copy(alpha = 0.85f),
    contentDescription: String? = null,
) {
    LogoLoadingMark(
        modifier = modifier.testTag("logo_loading_inline"),
        size = size,
        progress = progress,
        ringColor = ringColor,
        trackColor = ringColor.copy(alpha = 0.24f),
        emblemColor = emblemColor,
        secondaryEmblemColor = secondaryEmblemColor,
        contentDescription = contentDescription,
    )
}

/**
 * Frosted (or opaque fallback) centered card showing the branded logo loading indicator,
 * multi-line localized message (supports long Hindi labels), optional determinate `"n / total"`
 * counter, 10 s escalation message, and optional Cancel action.
 */
@Composable
fun LogoLoadingCard(
    message: String,
    modifier: Modifier = Modifier,
    progress: Float? = null,
    currentCount: Int? = null,
    totalCount: Int? = null,
    escalatedMessage: String? = null,
    isEscalated: Boolean = false,
    cancelLabel: String? = null,
    onCancel: (() -> Unit)? = null,
) {
    val liveCd = if (isEscalated && !escalatedMessage.isNullOrBlank()) {
        "$message. $escalatedMessage"
    } else {
        message
    }

    LiquidGlassCard(
        modifier = modifier
            .widthIn(max = 320.dp)
            .fillMaxWidth()
            .semantics {
                liveRegion = LiveRegionMode.Polite
                contentDescription = liveCd
            },
        elevated = true,
        cornerRadius = 26.dp,
        contentPadding = PaddingValues(24.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LogoLoadingMark(
                size = 56.dp,
                progress = progress,
                contentDescription = stringResource(R.string.cd_loading),
                modifier = Modifier.testTag("logo_loading_mark"),
            )

            if (currentCount != null && totalCount != null && totalCount > 0) {
                Text(
                    text = stringResource(R.string.loading_progress_count, currentCount, totalCount),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("logo_loading_progress_text"),
                )
            } else if (progress != null) {
                val pct = (progress.coerceIn(0f, 1f) * 100f).toInt()
                Text(
                    text = "$pct%",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("logo_loading_progress_text"),
                )
            }

            Text(
                text = message,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("feedback_loading_message"),
            )

            if (isEscalated && !escalatedMessage.isNullOrBlank()) {
                Text(
                    text = escalatedMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("feedback_loading_escalated_text"),
                )
            }

            if (onCancel != null) {
                Spacer(modifier = Modifier.height(2.dp))
                OutlinedButton(
                    onClick = onCancel,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("feedback_loading_cancel"),
                ) {
                    Text(
                        text = cancelLabel ?: stringResource(R.string.cancel_label),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

/**
 * Full-screen branded loading overlay for first load after sign-in, child switch, or blocking refresh.
 * Blocks taps behind the card; triggers [onCancel] on Back when cancellable and avoids trapping Back
 * unless [lockBackWhenNonCancellable] is explicitly enabled.
 */
@Composable
fun LogoLoadingFullScreen(
    visible: Boolean,
    message: String,
    modifier: Modifier = Modifier,
    progress: Float? = null,
    currentCount: Int? = null,
    totalCount: Int? = null,
    escalatedMessage: String? = null,
    isEscalated: Boolean = false,
    cancelLabel: String? = null,
    onCancel: (() -> Unit)? = null,
    lockBackWhenNonCancellable: Boolean = false,
    testTag: String = "logo_loading_fullscreen",
) {
    val reduceMotion = LocalReduceMotion.current
    val supportsGlass = LocalGlassCapability.current.supportsLiquidGlass

    AnimatedVisibility(
        visible = visible,
        enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(180)),
        exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(180)),
        modifier = modifier.fillMaxSize(),
    ) {
        if (onCancel != null) {
            BackHandler(enabled = true, onBack = onCancel)
        } else if (lockBackWhenNonCancellable) {
            BackHandler(enabled = true) {}
        }

        val backdropColor = if (supportsGlass) {
            MaterialTheme.colorScheme.background.copy(alpha = 0.78f)
        } else {
            MaterialTheme.colorScheme.background.copy(alpha = 0.96f)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(backdropColor)
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            event.changes.forEach { it.consume() }
                        }
                    }
                }
                .windowInsetsPadding(rememberSafeDrawingWindowInsets())
                .padding(24.dp)
                .testTag(testTag),
            contentAlignment = Alignment.Center,
        ) {
            LogoLoadingCard(
                message = message,
                progress = progress,
                currentCount = currentCount,
                totalCount = totalCount,
                escalatedMessage = escalatedMessage,
                isEscalated = isEscalated,
                cancelLabel = cancelLabel,
                onCancel = onCancel,
                modifier = Modifier.testTag("${testTag}_card"),
            )
        }
    }
}
