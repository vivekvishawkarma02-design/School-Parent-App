package com.example.parent.ui.feedback

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.parent.R
import com.example.parent.ui.theme.LiquidGlassCard
import com.example.parent.ui.theme.LocalGlassCapability
import com.example.parent.ui.theme.LocalGlassColors
import com.example.parent.ui.theme.LocalReduceMotion
import com.example.parent.ui.theme.LocalSemanticColors
import com.example.parent.ui.theme.rememberSafeDrawingWindowInsets
import com.example.parent.ui.theme.rememberStatusAndCutoutTopInsets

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
    val glassColors = LocalGlassColors.current
    val semanticColors = LocalSemanticColors.current

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Top non-blocking banner (never overlaps bottom bar)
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
                val (icon, accentColor) = when (active.severity) {
                    FeedbackSeverity.SUCCESS -> Icons.Rounded.CheckCircle to semanticColors.present
                    FeedbackSeverity.INFO -> Icons.Rounded.Info to MaterialTheme.colorScheme.primary
                    FeedbackSeverity.WARNING -> Icons.Rounded.WarningAmber to MaterialTheme.colorScheme.tertiary
                    FeedbackSeverity.ERROR -> Icons.Rounded.ErrorOutline to MaterialTheme.colorScheme.error
                }
                val shape = RoundedCornerShape(20.dp)
                val containerColor = if (glassCapability.supportsLiquidGlass) {
                    glassColors.cardElevatedFill
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                }
                val shadowModifier = if (glassCapability.supportsLiquidGlass) {
                    Modifier.shadow(6.dp, shape)
                } else {
                    Modifier
                }

                Surface(
                    shape = shape,
                    color = containerColor,
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.50f)),
                    modifier = shadowModifier
                        .fillMaxWidth()
                        .testTag("feedback_banner")
                        .semantics { liveRegion = LiveRegionMode.Polite },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = active.message,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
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
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        // 2. Centered confirm dialog with dim scrim
        if (confirm != null) {
            val activeConfirm = confirm!!
            BackHandler(onBack = controller::dismissConfirm)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = controller::dismissConfirm,
                    )
                    .windowInsetsPadding(rememberSafeDrawingWindowInsets())
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                LiquidGlassCard(
                    modifier = Modifier
                        .widthIn(max = 400.dp)
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        )
                        .testTag("feedback_confirm_dialog"),
                    elevated = true,
                    cornerRadius = 26.dp,
                    contentPadding = PaddingValues(22.dp),
                ) {
                    Text(
                        text = activeConfirm.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = activeConfirm.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = controller::dismissConfirm,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("feedback_confirm_cancel"),
                        ) {
                            Text(text = activeConfirm.cancelLabel)
                        }
                        Button(
                            onClick = controller::acceptConfirm,
                            shape = RoundedCornerShape(14.dp),
                            colors = if (activeConfirm.isDestructive) {
                                ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError,
                                )
                            } else {
                                ButtonDefaults.buttonColors()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("feedback_confirm_accept"),
                        ) {
                            Text(text = activeConfirm.confirmLabel)
                        }
                    }
                }
            }
        }

        // 3. Centered loading card with dim scrim (consumes taps cleanly, avoids bottom bar)
        if (loading != null) {
            val activeLoading = loading!!
            BackHandler(enabled = true) {}
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.42f))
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
                LiquidGlassCard(
                    modifier = Modifier
                        .widthIn(max = 320.dp)
                        .fillMaxWidth()
                        .testTag("feedback_loading_card"),
                    elevated = true,
                    cornerRadius = 26.dp,
                    contentPadding = PaddingValues(24.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(34.dp),
                            strokeWidth = 3.dp,
                        )
                        Text(
                            text = activeLoading.message,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("feedback_loading_message"),
                        )
                        if (activeLoading.isEscalated) {
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = activeLoading.escalatedMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.tertiary,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("feedback_loading_escalated_text"),
                            )
                        }
                    }
                }
            }
        }
    }
}
