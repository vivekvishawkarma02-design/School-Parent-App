package com.example.parent.ui.feedback

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class FeedbackSeverity {
    SUCCESS,
    INFO,
    WARNING,
    ERROR,
}

data class FeedbackMessage(
    val id: Long,
    val message: String,
    val severity: FeedbackSeverity,
    val durationMs: Long = FeedbackController.DEFAULT_BANNER_DURATION_MS,
)

data class ConfirmDialogState(
    val title: String,
    val message: String,
    val confirmLabel: String,
    val cancelLabel: String,
    val isDestructive: Boolean = false,
    val onConfirm: () -> Unit,
    val onDismiss: () -> Unit = {},
)

data class LoadingDialogState(
    val message: String,
    val escalatedMessage: String,
    val isEscalated: Boolean = false,
)

class FeedbackController(
    private val scope: CoroutineScope,
    private val timeProvider: () -> Long = { System.currentTimeMillis() },
    private val duplicateWindowMs: Long = DEFAULT_DUPLICATE_WINDOW_MS,
    private val defaultBannerDurationMs: Long = DEFAULT_BANNER_DURATION_MS,
    private val loadingEscalationDelayMs: Long = DEFAULT_LOADING_ESCALATION_MS,
    private val defaultFallbackMessage: String = DEFAULT_FALLBACK_MESSAGE,
) {
    private val _currentBanner = MutableStateFlow<FeedbackMessage?>(null)
    val currentBanner: StateFlow<FeedbackMessage?> = _currentBanner.asStateFlow()

    private val _confirmDialog = MutableStateFlow<ConfirmDialogState?>(null)
    val confirmDialog: StateFlow<ConfirmDialogState?> = _confirmDialog.asStateFlow()

    private val _loadingState = MutableStateFlow<LoadingDialogState?>(null)
    val loadingState: StateFlow<LoadingDialogState?> = _loadingState.asStateFlow()

    private val _isBlockingOverlayActive = MutableStateFlow(false)
    val isBlockingOverlayActive: StateFlow<Boolean> = _isBlockingOverlayActive.asStateFlow()

    private val queue = ArrayDeque<FeedbackMessage>()
    private var nextId = 1L
    private var lastSubmittedKey: Pair<FeedbackSeverity, String>? = null
    private var lastSubmittedAtMs: Long = Long.MIN_VALUE
    private var dismissJob: Job? = null
    private var loadingDepth = 0

    fun showBanner(
        message: String,
        severity: FeedbackSeverity = FeedbackSeverity.INFO,
        durationMs: Long = defaultBannerDurationMs,
        sanitizeFallback: String = defaultFallbackMessage,
    ): Boolean {
        val clean = FeedbackSanitizer.sanitize(message, sanitizeFallback)
        if (clean.isBlank()) return false

        val now = timeProvider()
        val key = severity to clean
        if (
            lastSubmittedAtMs != Long.MIN_VALUE &&
            (now - lastSubmittedAtMs) < duplicateWindowMs &&
            lastSubmittedKey == key
        ) {
            return false
        }

        lastSubmittedKey = key
        lastSubmittedAtMs = now

        val entry = FeedbackMessage(
            id = nextId++,
            message = clean,
            severity = severity,
            durationMs = durationMs.coerceAtLeast(1L),
        )
        queue.addLast(entry)
        if (_currentBanner.value == null) {
            presentNextFromQueue()
        }
        return true
    }

    fun showSuccess(message: String, durationMs: Long = defaultBannerDurationMs): Boolean =
        showBanner(message = message, severity = FeedbackSeverity.SUCCESS, durationMs = durationMs)

    fun showInfo(message: String, durationMs: Long = defaultBannerDurationMs): Boolean =
        showBanner(message = message, severity = FeedbackSeverity.INFO, durationMs = durationMs)

    fun showWarning(message: String, durationMs: Long = defaultBannerDurationMs): Boolean =
        showBanner(message = message, severity = FeedbackSeverity.WARNING, durationMs = durationMs)

    fun showError(message: String, durationMs: Long = defaultBannerDurationMs): Boolean =
        showBanner(message = message, severity = FeedbackSeverity.ERROR, durationMs = durationMs)

    fun dismissBanner() {
        dismissJob?.cancel()
        dismissJob = null
        _currentBanner.value = null
        if (queue.isNotEmpty()) {
            presentNextFromQueue()
        }
    }

    fun showConfirm(
        title: String,
        message: String,
        confirmLabel: String,
        cancelLabel: String,
        isDestructive: Boolean = false,
        onConfirm: () -> Unit,
        onDismiss: () -> Unit = {},
    ) {
        _confirmDialog.value = ConfirmDialogState(
            title = FeedbackSanitizer.sanitize(title, title),
            message = FeedbackSanitizer.sanitize(message, defaultFallbackMessage),
            confirmLabel = confirmLabel,
            cancelLabel = cancelLabel,
            isDestructive = isDestructive,
            onConfirm = onConfirm,
            onDismiss = onDismiss,
        )
        refreshBlockingFlag()
    }

    fun dismissConfirm() {
        val current = _confirmDialog.value
        _confirmDialog.value = null
        refreshBlockingFlag()
        current?.onDismiss?.invoke()
    }

    fun acceptConfirm() {
        val current = _confirmDialog.value
        _confirmDialog.value = null
        refreshBlockingFlag()
        current?.onConfirm?.invoke()
    }

    suspend fun <T> withLoading(
        message: String,
        escalatedMessage: String = DEFAULT_LONG_WAIT_MESSAGE,
        block: suspend () -> T,
    ): T {
        val cleanMessage = FeedbackSanitizer.sanitize(message, message)
        val cleanEscalated = FeedbackSanitizer.sanitize(escalatedMessage, escalatedMessage)
        loadingDepth += 1
        _loadingState.value = LoadingDialogState(
            message = cleanMessage,
            escalatedMessage = cleanEscalated,
            isEscalated = false,
        )
        refreshBlockingFlag()

        val escalationJob = scope.launch {
            delay(loadingEscalationDelayMs)
            val current = _loadingState.value
            if (current != null && loadingDepth > 0) {
                _loadingState.value = current.copy(isEscalated = true)
            }
        }

        return try {
            block()
        } finally {
            escalationJob.cancel()
            loadingDepth = (loadingDepth - 1).coerceAtLeast(0)
            if (loadingDepth == 0) {
                _loadingState.value = null
                refreshBlockingFlag()
            }
        }
    }

    fun clearAll() {
        dismissJob?.cancel()
        dismissJob = null
        queue.clear()
        _currentBanner.value = null
        _confirmDialog.value = null
        loadingDepth = 0
        _loadingState.value = null
        refreshBlockingFlag()
    }

    private fun presentNextFromQueue() {
        val next = queue.removeFirstOrNull() ?: return
        _currentBanner.value = next
        dismissJob?.cancel()
        dismissJob = scope.launch {
            delay(next.durationMs)
            _currentBanner.value = null
            if (queue.isNotEmpty()) {
                presentNextFromQueue()
            }
        }
    }

    private fun refreshBlockingFlag() {
        _isBlockingOverlayActive.value =
            _loadingState.value != null || _confirmDialog.value != null
    }

    companion object {
        const val DEFAULT_DUPLICATE_WINDOW_MS = 2_000L
        const val DEFAULT_BANNER_DURATION_MS = 2_500L
        const val DEFAULT_LOADING_ESCALATION_MS = 10_000L
        const val DEFAULT_FALLBACK_MESSAGE = "Something went wrong. Please try again."
        const val DEFAULT_LONG_WAIT_MESSAGE = "Taking longer than usual…"
    }
}
