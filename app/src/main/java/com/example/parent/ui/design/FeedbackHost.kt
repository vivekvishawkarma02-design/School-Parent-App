package com.example.parent.ui.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.parent.ui.feedback.AppFeedbackHost
import com.example.parent.ui.feedback.FeedbackController
import com.example.parent.ui.feedback.FeedbackMessage
import com.example.parent.ui.feedback.FeedbackSeverity
import kotlinx.coroutines.flow.StateFlow

/**
 * Facade over [FeedbackController] enforcing one-at-a-time replacement (new replaces old)
 * and standardized banner durations for success, error, info, and undo messages.
 */
class DesignFeedbackController(
    val delegate: FeedbackController,
) {
    val currentBanner: StateFlow<FeedbackMessage?>
        get() = delegate.currentBanner

    fun showSuccess(message: String): Boolean = delegate.showBanner(
        message = message,
        severity = FeedbackSeverity.SUCCESS,
        durationMs = DesignTokens.Motion.SUCCESS_BANNER_DURATION_MS,
        replaceActive = true,
    )

    fun showError(
        message: String,
        retryLabel: String? = null,
        onRetry: (() -> Unit)? = null,
    ): Boolean = delegate.showBanner(
        message = message,
        severity = FeedbackSeverity.ERROR,
        durationMs = DesignTokens.Motion.ERROR_BANNER_DURATION_MS,
        actionLabel = if (onRetry != null) retryLabel else null,
        onAction = onRetry,
        replaceActive = true,
    )

    fun showInfo(message: String): Boolean = delegate.showBanner(
        message = message,
        severity = FeedbackSeverity.INFO,
        durationMs = DesignTokens.Motion.INFO_BANNER_DURATION_MS,
        replaceActive = true,
    )

    fun showUndo(
        message: String,
        undoLabel: String,
        onUndo: () -> Unit,
    ): Boolean = delegate.showBanner(
        message = message,
        severity = FeedbackSeverity.INFO,
        durationMs = DesignTokens.Motion.UNDO_BANNER_DURATION_MS,
        actionLabel = undoLabel,
        onAction = onUndo,
        replaceActive = true,
    )

    fun dismiss() = delegate.dismissBanner()
}

@Composable
fun rememberDesignFeedbackController(
    delegate: FeedbackController,
): DesignFeedbackController = remember(delegate) { DesignFeedbackController(delegate) }

/**
 * Root feedback overlay wrapping [AppFeedbackHost] and firing a subtle light haptic
 * when a new success banner arrives and vibration feedback is enabled.
 */
@Composable
fun FeedbackHost(
    controller: FeedbackController,
    modifier: Modifier = Modifier,
    vibrationEnabled: Boolean = LocalVibrationEnabled.current,
) {
    val banner by controller.currentBanner.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(banner?.id) {
        if (banner?.severity == FeedbackSeverity.SUCCESS) {
            performLightHapticIfEnabled(haptic, vibrationEnabled)
        }
    }

    AppFeedbackHost(
        controller = controller,
        modifier = modifier,
    )
}
