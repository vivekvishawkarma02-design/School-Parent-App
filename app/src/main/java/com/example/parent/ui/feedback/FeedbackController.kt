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
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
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
    val progress: Float? = null,
    val currentCount: Int? = null,
    val totalCount: Int? = null,
    val cancellable: Boolean = false,
    val cancelLabel: String? = null,
    val onCancel: (() -> Unit)? = null,
)

class FeedbackController(
    private val scope: CoroutineScope,
    private val timeProvider: () -> Long = { System.currentTimeMillis() },
    private val duplicateWindowMs: Long = DEFAULT_DUPLICATE_WINDOW_MS,
    private val defaultBannerDurationMs: Long = DEFAULT_BANNER_DURATION_MS,
    private val loadingEscalationDelayMs: Long = DEFAULT_LOADING_ESCALATION_MS,
    private val defaultFallbackMessage: String = DEFAULT_FALLBACK_MESSAGE,
    private val loadingShowDelayMs: Long = DEFAULT_LOADING_SHOW_DELAY_MS,
    private val loadingMinVisibleMs: Long = DEFAULT_LOADING_MIN_VISIBLE_MS,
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
    private var showLoadingJob: Job? = null
    private var escalationJob: Job? = null
    private var loadingDepth = 0
    private var pendingLoadingState: LoadingDialogState? = null
    private var loadingShownAtMs: Long? = null

    fun showBanner(
        message: String,
        severity: FeedbackSeverity = FeedbackSeverity.INFO,
        durationMs: Long = defaultBannerDurationMs,
        sanitizeFallback: String = defaultFallbackMessage,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null,
        replaceActive: Boolean = false,
    ): Boolean {
        val clean = FeedbackSanitizer.sanitize(message, sanitizeFallback)
        if (clean.isBlank()) return false

        val now = timeProvider()
        val key = severity to clean
        if (
            onAction == null &&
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
            actionLabel = actionLabel?.trim()?.takeIf { it.isNotEmpty() },
            onAction = onAction,
        )
        if (replaceActive) {
            dismissJob?.cancel()
            queue.clear()
            queue.addLast(entry)
            presentNextFromQueue()
            return true
        }
        queue.addLast(entry)
        if (_currentBanner.value == null) {
            presentNextFromQueue()
        } else if (onAction != null) {
            dismissJob?.cancel()
            presentNextFromQueue()
        }
        return true
    }

    fun showSuccess(
        message: String,
        durationMs: Long = defaultBannerDurationMs,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null,
    ): Boolean = showBanner(
        message = message,
        severity = FeedbackSeverity.SUCCESS,
        durationMs = durationMs,
        actionLabel = actionLabel,
        onAction = onAction,
    )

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
        val current = _confirmDialog.value ?: return
        current.onConfirm.invoke()
        if (_confirmDialog.value === current) {
            _confirmDialog.value = null
            refreshBlockingFlag()
        }
    }

    fun showLoading(
        message: String,
        escalatedMessage: String = DEFAULT_LONG_WAIT_MESSAGE,
        progress: Float? = null,
        currentCount: Int? = null,
        totalCount: Int? = null,
        cancellable: Boolean = false,
        cancelLabel: String? = null,
        onCancel: (() -> Unit)? = null,
    ) {
        val cleanMessage = FeedbackSanitizer.sanitize(message, message)
        val cleanEscalated = FeedbackSanitizer.sanitize(escalatedMessage, escalatedMessage)
        val nextState = LoadingDialogState(
            message = cleanMessage,
            escalatedMessage = cleanEscalated,
            isEscalated = false,
            progress = progress?.coerceIn(0f, 1f),
            currentCount = currentCount,
            totalCount = totalCount,
            cancellable = cancellable,
            cancelLabel = cancelLabel,
            onCancel = onCancel,
        )
        loadingDepth += 1
        pendingLoadingState = nextState

        if (_loadingState.value != null) {
            _loadingState.value = nextState.copy(isEscalated = _loadingState.value?.isEscalated == true)
            refreshBlockingFlag()
            return
        }

        if (showLoadingJob == null) {
            showLoadingJob = scope.launch {
                if (loadingShowDelayMs > 0L) {
                    delay(loadingShowDelayMs)
                }
                if (loadingDepth > 0 && pendingLoadingState != null) {
                    _loadingState.value = pendingLoadingState
                    loadingShownAtMs = timeProvider()
                    refreshBlockingFlag()
                    startEscalationTimer()
                }
            }
        }
    }

    fun updateLoadingProgress(
        progress: Float? = null,
        currentCount: Int? = null,
        totalCount: Int? = null,
        message: String? = null,
    ) {
        val base = _loadingState.value ?: pendingLoadingState ?: return
        val cleanMsg = message?.let { FeedbackSanitizer.sanitize(it, it) } ?: base.message
        val updated = base.copy(
            message = cleanMsg,
            progress = progress?.coerceIn(0f, 1f) ?: base.progress,
            currentCount = currentCount ?: base.currentCount,
            totalCount = totalCount ?: base.totalCount,
        )
        pendingLoadingState = updated
        if (_loadingState.value != null) {
            _loadingState.value = updated
        }
    }

    suspend fun hideLoading() {
        loadingDepth = (loadingDepth - 1).coerceAtLeast(0)
        if (loadingDepth > 0) return

        showLoadingJob?.cancel()
        showLoadingJob = null

        val shownAt = loadingShownAtMs
        if (shownAt != null && loadingMinVisibleMs > 0L) {
            val elapsed = (timeProvider() - shownAt).coerceAtLeast(0L)
            val remaining = loadingMinVisibleMs - elapsed
            if (remaining > 0L) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                    delay(remaining)
                }
            }
        }

        if (loadingDepth == 0) {
            escalationJob?.cancel()
            escalationJob = null
            loadingShownAtMs = null
            pendingLoadingState = null
            _loadingState.value = null
            refreshBlockingFlag()
        }
    }

    fun cancelLoading() {
        val activeCancel = _loadingState.value?.onCancel ?: pendingLoadingState?.onCancel
        showLoadingJob?.cancel()
        showLoadingJob = null
        escalationJob?.cancel()
        escalationJob = null
        loadingDepth = 0
        loadingShownAtMs = null
        pendingLoadingState = null
        _loadingState.value = null
        refreshBlockingFlag()
        activeCancel?.invoke()
    }

    suspend fun <T> withLoading(
        message: String,
        escalatedMessage: String = DEFAULT_LONG_WAIT_MESSAGE,
        progress: Float? = null,
        currentCount: Int? = null,
        totalCount: Int? = null,
        cancellable: Boolean = false,
        cancelLabel: String? = null,
        onCancel: (() -> Unit)? = null,
        block: suspend () -> T,
    ): T {
        showLoading(
            message = message,
            escalatedMessage = escalatedMessage,
            progress = progress,
            currentCount = currentCount,
            totalCount = totalCount,
            cancellable = cancellable,
            cancelLabel = cancelLabel,
            onCancel = onCancel,
        )
        return try {
            block()
        } finally {
            hideLoading()
        }
    }

    fun clearAll() {
        dismissJob?.cancel()
        dismissJob = null
        showLoadingJob?.cancel()
        showLoadingJob = null
        escalationJob?.cancel()
        escalationJob = null
        queue.clear()
        _currentBanner.value = null
        _confirmDialog.value = null
        loadingDepth = 0
        loadingShownAtMs = null
        pendingLoadingState = null
        _loadingState.value = null
        refreshBlockingFlag()
    }

    private fun startEscalationTimer() {
        escalationJob?.cancel()
        escalationJob = scope.launch {
            delay(loadingEscalationDelayMs)
            val current = _loadingState.value
            if (current != null && loadingDepth > 0) {
                _loadingState.value = current.copy(isEscalated = true)
            }
        }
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
        const val DEFAULT_LOADING_SHOW_DELAY_MS = 300L
        const val DEFAULT_LOADING_MIN_VISIBLE_MS = 500L
        const val DEFAULT_FALLBACK_MESSAGE = "Something went wrong. Please try again."
        const val DEFAULT_LONG_WAIT_MESSAGE = "Taking longer than usual…"
    }
}
