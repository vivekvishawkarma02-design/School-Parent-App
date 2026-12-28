package com.example.parent.ui.feedback

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.parent.R
import com.example.parent.ui.design.AppTextButton
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.ShortDialogSurface
import com.example.parent.ui.theme.LocalGlassCapability
import com.example.parent.ui.theme.LocalReduceMotion
import com.example.parent.ui.theme.LogoLoadingCard
import com.example.parent.ui.theme.StatusTone
import com.example.parent.ui.theme.rememberSafeDrawingWindowInsets
import com.example.parent.ui.theme.rememberStatusAndCutoutTopInsets
import com.example.parent.ui.theme.rememberStatusToneColors

/**
 * Renders the top non-blocking feedback banner, centered loading card, and centered confirm dialog.
 * Intended to sit above main content and below OfflineBlockingDialog in the root Box.
 */
@Composable
fun AppFeedbackHost(
    controller: FeedbackController,
    modifier: Modifier = Modifier,
) {
    val banner by controller.currentBanner.collectAsStateWithLifecycle()
    val confirm by controller.confirmDialog.collectAsStateWithLifecycle()
    val loading by controller.loadingState.collectAsStateWithLifecycle()

    val reduceMotion = LocalReduceMotion.current
    val glassCapability = LocalGlassCapability.current

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Top non-blocking banner (never overlaps bottom bar or ad card)
        AnimatedVisibility(
            visible = banner != null,
            enter = if (reduceMotion) EnterTransition.None else fadeIn() + slideInVertically { -it },
            exit = if (reduceMotion) ExitTransition.None else fadeOut() + slideOutVertically { -it },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(rememberStatusAndCutoutTopInsets())
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .widthIn(max = 560.dp)
                .fillMaxWidth(),
        ) {
            val active = banner
            if (active != null) {
                val (icon, tone) = when (active.severity) {
                    FeedbackSeverity.SUCCESS -> Icons.Rounded.CheckCircle to StatusTone.SUCCESS
                    FeedbackSeverity.INFO -> Icons.Rounded.Info to StatusTone.INFO
                    FeedbackSeverity.WARNING -> Icons.Rounded.WarningAmber to StatusTone.WARNING
                    FeedbackSeverity.ERROR -> Icons.Rounded.ErrorOutline to StatusTone.DANGER
                }
                val toneColors = rememberStatusToneColors(tone)
                val shape = RoundedCornerShape(DesignTokens.Radius.indicator)

                Surface(
                    shape = shape,
                    color = toneColors.containerColor,
                    border = BorderStroke(1.dp, toneColors.borderColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("feedback_banner")
                        .semantics { liveRegion = LiveRegionMode.Polite },
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            val iconScale = remember(active.id, active.severity, reduceMotion) {
                                Animatable(
                                    if (active.severity == FeedbackSeverity.SUCCESS && !reduceMotion) 0.72f else 1f,
                                )
                            }
                            LaunchedEffect(active.id, active.severity, reduceMotion) {
                                if (active.severity == FeedbackSeverity.SUCCESS && !reduceMotion) {
                                    iconScale.animateTo(
                                        targetValue = 1f,
                                        animationSpec = tween(
                                            durationMillis = DesignTokens.Motion.TAB_SWITCH_MS,
                                            easing = DesignTokens.Motion.easing,
                                        ),
                                    )
                                }
                            }
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = toneColors.onContainerColor,
                                modifier = Modifier
                                    .size(22.dp)
                                    .graphicsLayer {
                                        scaleX = iconScale.value
                                        scaleY = iconScale.value
                                    },
                            )
                            Text(
                                text = active.message,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = toneColors.onContainerColor,
                                maxLines = 4,
                                softWrap = true,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("feedback_banner_text"),
                            )
                            IconButton(
                                onClick = controller::dismissBanner,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("feedback_banner_dismiss"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.close_label),
                                    tint = toneColors.onContainerColor,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        if (active.actionLabel != null && active.onAction != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(end = 8.dp),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                TextButton(
                                    onClick = {
                                        active.onAction.invoke()
                                        controller.dismissBanner()
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("feedback_banner_action"),
                                ) {
                                    Text(
                                        text = active.actionLabel,
                                        color = toneColors.onContainerColor,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2,
                                        softWrap = true,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Centered confirm dialog with standard ~40% dim scrim and single flat surface
        val activeConfirm = confirm
        if (activeConfirm != null) {
            BackHandler(onBack = controller::dismissConfirm)
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(DesignTokens.Semantic.dialogScrim)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = controller::dismissConfirm,
                        ),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(rememberSafeDrawingWindowInsets())
                        .padding(DesignTokens.Touch.dialogSideMargin),
                    contentAlignment = Alignment.Center,
                ) {
                    ShortDialogSurface(
                        title = activeConfirm.title,
                        testTag = "feedback_confirm_dialog",
                        actions = {
                            AppTextButton(
                                text = activeConfirm.cancelLabel,
                                onClick = controller::dismissConfirm,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                testTag = "feedback_confirm_cancel",
                            )
                            AppTextButton(
                                text = activeConfirm.confirmLabel,
                                onClick = controller::acceptConfirm,
                                contentColor = if (activeConfirm.isDestructive) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                testTag = "feedback_confirm_accept",
                            )
                        },
                    ) {
                        Text(
                            text = activeConfirm.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // 3. Centered branded loading card with dim scrim (smooth fade, consumes taps cleanly)
        AnimatedVisibility(
            visible = loading != null,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(180)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(180)),
            modifier = Modifier.fillMaxSize(),
        ) {
            val activeLoading = loading
            if (activeLoading != null) {
                val canCancel = activeLoading.cancellable && activeLoading.onCancel != null
                BackHandler(enabled = true) {
                    if (canCancel) {
                        controller.cancelLoading()
                    }
                }
                val overlayColor = if (glassCapability.supportsLiquidGlass) {
                    DesignTokens.Semantic.loadingScrimGlass
                } else {
                    DesignTokens.Semantic.loadingScrimOpaque
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(overlayColor)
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
                        .testTag("feedback_loading_overlay"),
                    contentAlignment = Alignment.Center,
                ) {
                    LogoLoadingCard(
                        message = activeLoading.message,
                        progress = activeLoading.progress,
                        currentCount = activeLoading.currentCount,
                        totalCount = activeLoading.totalCount,
                        escalatedMessage = activeLoading.escalatedMessage,
                        isEscalated = activeLoading.isEscalated,
                        cancelLabel = activeLoading.cancelLabel,
                        onCancel = if (canCancel) ({ controller.cancelLoading() }) else null,
                        modifier = Modifier.testTag("feedback_loading_card"),
                    )
                }
            }
        }
    }
}
