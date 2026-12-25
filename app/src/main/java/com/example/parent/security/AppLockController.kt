package com.example.parent.security

import android.os.SystemClock
import com.example.parent.model.AppLockGraceDelay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class AppLockStatusKind {
    NONE,
    CANCELLED,
    LOCKOUT,
    HARDWARE_ERROR,
    NO_CREDENTIAL,
}

data class AppLockUiState(
    val isEnabled: Boolean = false,
    val graceDelay: AppLockGraceDelay = AppLockGraceDelay.SECONDS_30,
    val isLocked: Boolean = false,
    val isPrompting: Boolean = false,
    val canRetryWithDeviceCredential: Boolean = false,
    val statusKind: AppLockStatusKind = AppLockStatusKind.NONE,
    val systemMessage: String? = null,
    val autoPromptToken: Int = 0,
)

/**
 * Process-local App Lock state machine managing cold start locking,
 * configurable background grace delays, failure/lockout recovery, and zero-data-leak gating.
 */
class AppLockStateMachine(
    private val timeProvider: () -> Long = { SystemClock.elapsedRealtime() },
) {
    private val _state = MutableStateFlow(AppLockUiState())
    val state: StateFlow<AppLockUiState> = _state.asStateFlow()

    private var lastBackgroundedAtMs: Long? = null
    private var hasUnlockedThisProcess: Boolean = false
    private var lastAutoPromptedAtToken: Int = -1

    fun syncPreferences(
        enabled: Boolean,
        graceDelay: AppLockGraceDelay,
        isAuthenticatedSession: Boolean,
    ) {
        _state.update { current ->
            val shouldColdLock = enabled && isAuthenticatedSession && !hasUnlockedThisProcess && !current.isLocked
            val nextLocked = if (!enabled || !isAuthenticatedSession) false else (current.isLocked || shouldColdLock)
            val nextToken = if (shouldColdLock) current.autoPromptToken + 1 else current.autoPromptToken
            current.copy(
                isEnabled = enabled,
                graceDelay = graceDelay,
                isLocked = nextLocked,
                isPrompting = if (!nextLocked) false else current.isPrompting,
                canRetryWithDeviceCredential = if (!nextLocked) false else current.canRetryWithDeviceCredential,
                statusKind = if (!nextLocked) AppLockStatusKind.NONE else current.statusKind,
                systemMessage = if (!nextLocked) null else current.systemMessage,
                autoPromptToken = nextToken,
            )
        }
        if (!enabled || !isAuthenticatedSession) {
            lastBackgroundedAtMs = null
        }
    }

    /**
     * Evaluates cold-start lock once initial preferences + auth session are known.
     */
    fun onSessionReady(
        isAuthenticatedSession: Boolean,
        justCompletedInteractiveSignIn: Boolean,
    ) {
        if (!isAuthenticatedSession) {
            hasUnlockedThisProcess = false
            lastBackgroundedAtMs = null
            _state.update {
                it.copy(
                    isLocked = false,
                    isPrompting = false,
                    canRetryWithDeviceCredential = false,
                    statusKind = AppLockStatusKind.NONE,
                    systemMessage = null,
                )
            }
            return
        }

        if (justCompletedInteractiveSignIn) {
            hasUnlockedThisProcess = true
            lastBackgroundedAtMs = null
            _state.update {
                it.copy(
                    isLocked = false,
                    isPrompting = false,
                    canRetryWithDeviceCredential = false,
                    statusKind = AppLockStatusKind.NONE,
                    systemMessage = null,
                )
            }
            return
        }

        val current = _state.value
        if (current.isEnabled && !hasUnlockedThisProcess && !current.isLocked) {
            _state.update {
                it.copy(
                    isLocked = true,
                    isPrompting = false,
                    canRetryWithDeviceCredential = false,
                    statusKind = AppLockStatusKind.NONE,
                    systemMessage = null,
                    autoPromptToken = it.autoPromptToken + 1,
                )
            }
        }
    }

    fun onBackgrounded(isAuthenticatedSession: Boolean) {
        val current = _state.value
        if (!current.isEnabled || !isAuthenticatedSession) {
            lastBackgroundedAtMs = null
            return
        }
        // Do not overwrite timestamp if already locked or inside the system BiometricPrompt sheet.
        if (current.isLocked || current.isPrompting) return
        lastBackgroundedAtMs = timeProvider()
    }

    fun onForegrounded(isAuthenticatedSession: Boolean) {
        val current = _state.value
        if (!current.isEnabled || !isAuthenticatedSession) {
            lastBackgroundedAtMs = null
            return
        }

        if (current.isPrompting || current.isLocked) {
            return
        }

        val bgAt = lastBackgroundedAtMs
        lastBackgroundedAtMs = null

        val shouldLock = if (!hasUnlockedThisProcess) {
            true
        } else if (bgAt != null) {
            val elapsedMs = (timeProvider() - bgAt).coerceAtLeast(0L)
            elapsedMs >= current.graceDelay.durationMs
        } else {
            false
        }

        if (shouldLock) {
            _state.update {
                it.copy(
                    isLocked = true,
                    isPrompting = false,
                    canRetryWithDeviceCredential = false,
                    statusKind = AppLockStatusKind.NONE,
                    systemMessage = null,
                    autoPromptToken = it.autoPromptToken + 1,
                )
            }
        }
    }

    fun markPromptStarted() {
        _state.update {
            it.copy(
                isPrompting = true,
                statusKind = AppLockStatusKind.NONE,
                systemMessage = null,
            )
        }
    }

    fun consumeAutoPromptIfNeeded(): Boolean {
        val current = _state.value
        if (!current.isLocked || current.isPrompting) return false
        if (lastAutoPromptedAtToken == current.autoPromptToken) return false
        lastAutoPromptedAtToken = current.autoPromptToken
        return true
    }

    fun onAuthenticationResult(result: BiometricAuthResult, wasEnableFlow: Boolean) {
        when (result) {
            BiometricAuthResult.Success -> {
                hasUnlockedThisProcess = true
                lastBackgroundedAtMs = null
                _state.update {
                    it.copy(
                        isEnabled = if (wasEnableFlow) true else it.isEnabled,
                        isLocked = false,
                        isPrompting = false,
                        canRetryWithDeviceCredential = false,
                        statusKind = AppLockStatusKind.NONE,
                        systemMessage = null,
                    )
                }
            }

            BiometricAuthResult.Cancelled -> {
                _state.update {
                    it.copy(
                        isEnabled = if (wasEnableFlow) false else it.isEnabled,
                        isPrompting = false,
                        statusKind = AppLockStatusKind.CANCELLED,
                        systemMessage = null,
                    )
                }
            }

            BiometricAuthResult.NoCredentialEnrolled -> {
                _state.update {
                    it.copy(
                        isEnabled = if (wasEnableFlow) false else it.isEnabled,
                        isPrompting = false,
                        canRetryWithDeviceCredential = false,
                        statusKind = AppLockStatusKind.NO_CREDENTIAL,
                        systemMessage = null,
                    )
                }
            }

            is BiometricAuthResult.Lockout -> {
                _state.update {
                    it.copy(
                        isEnabled = if (wasEnableFlow) false else it.isEnabled,
                        isPrompting = false,
                        canRetryWithDeviceCredential = false,
                        statusKind = AppLockStatusKind.LOCKOUT,
                        systemMessage = result.systemMessage,
                    )
                }
            }

            is BiometricAuthResult.HardwareError -> {
                _state.update {
                    it.copy(
                        isEnabled = if (wasEnableFlow) false else it.isEnabled,
                        isPrompting = false,
                        canRetryWithDeviceCredential = result.canRetryWithDeviceCredential,
                        statusKind = AppLockStatusKind.HARDWARE_ERROR,
                        systemMessage = result.systemMessage,
                    )
                }
            }
        }
    }

    fun onLockDisabled() {
        lastBackgroundedAtMs = null
        _state.update {
            it.copy(
                isEnabled = false,
                isLocked = false,
                isPrompting = false,
                canRetryWithDeviceCredential = false,
                statusKind = AppLockStatusKind.NONE,
                systemMessage = null,
            )
        }
    }

    fun onSignedOut() {
        hasUnlockedThisProcess = false
        lastBackgroundedAtMs = null
        _state.update {
            it.copy(
                isLocked = false,
                isPrompting = false,
                canRetryWithDeviceCredential = false,
                statusKind = AppLockStatusKind.NONE,
                systemMessage = null,
            )
        }
    }
}
