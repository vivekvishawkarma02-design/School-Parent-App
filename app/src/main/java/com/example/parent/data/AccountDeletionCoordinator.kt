package com.example.parent.data

import android.content.Context
import com.example.parent.auth.AuthDeleteResult
import com.example.parent.auth.AuthGateway
import com.example.parent.auth.SignInResult
import com.example.parent.diagnostics.CrashReporter
import com.example.parent.model.ChildSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AccountDeletionPhase {
    IDLE,
    DELETING_LINKS,
    DELETING_AUTH,
    REAUTHENTICATING,
    CLEARING_LOCAL,
    SUCCESS,
    OFFLINE_BLOCKED,
    REQUIRES_REAUTH,
    ERROR,
}

enum class AccountDeletionErrorKind {
    NONE,
    OFFLINE,
    UNLINK_PERMISSION_DENIED,
    UNLINK_FAILED,
    REAUTH_CANCELLED,
    REAUTH_FAILED,
    AUTH_DELETE_FAILED,
}

data class AccountDeletionUiState(
    val phase: AccountDeletionPhase = AccountDeletionPhase.IDLE,
    val errorKind: AccountDeletionErrorKind = AccountDeletionErrorKind.NONE,
    val unlinkedCount: Int = 0,
    val completedDemoOnly: Boolean = false,
) {
    val isBusy: Boolean
        get() = phase == AccountDeletionPhase.DELETING_LINKS ||
            phase == AccountDeletionPhase.DELETING_AUTH ||
            phase == AccountDeletionPhase.REAUTHENTICATING ||
            phase == AccountDeletionPhase.CLEARING_LOCAL
}

/**
 * Coordinates the read-only-compliant Play Store account deletion flow:
 * 1. Guards against offline deletion.
 * 2. Demo sessions skip backend calls and wipe local preferences/stores only.
 * 3. Live sessions first remove this guardian UID (`arrayRemove`) from every linked child summary
 *    using the sole permitted self-unlink path. If any child unlink fails, stops before deleting
 *    the Firebase Auth account so the guardian is never orphaned.
 * 4. Deletes the Firebase Auth account, triggering Google re-authentication automatically if
 *    Firebase reports `FirebaseAuthRecentLoginRequiredException`.
 * 5. Clears local DataStore preferences, NoticeUnreadStore, and signs out cleanly.
 */
class AccountDeletionCoordinator(
    private val authGateway: AuthGateway,
    private val preferences: ParentPreferences?,
    private val clearUnreadStore: () -> Unit,
    private val clearSelectedChildPath: () -> Unit,
    private val unlinkChild: suspend (documentPath: String, uid: String) -> UnlinkWriteResult,
    private val crashReporter: CrashReporter? = null,
    private val clearDiagnostics: () -> Unit = {},
    private val wipeFirestoreCache: suspend () -> Unit = {},
) {
    private val _state = MutableStateFlow(AccountDeletionUiState())
    val state: StateFlow<AccountDeletionUiState> = _state.asStateFlow()

    fun reset() {
        _state.value = AccountDeletionUiState()
    }

    suspend fun deleteAccount(
        uid: String?,
        isDemoSession: Boolean,
        isOnline: Boolean,
        children: List<ChildSummary>,
        activityContext: Context?,
    ): AccountDeletionUiState {
        if (!isOnline) {
            return setState(
                AccountDeletionUiState(
                    phase = AccountDeletionPhase.OFFLINE_BLOCKED,
                    errorKind = AccountDeletionErrorKind.OFFLINE,
                ),
            )
        }

        if (isDemoSession) {
            return clearLocalAndComplete(
                unlinkedCount = 0,
                completedDemoOnly = true,
            )
        }

        val cleanUid = uid?.trim().orEmpty()
        val pathsToUnlink = children
            .mapNotNull { it.child.documentPath.trim().takeIf { path -> path.isNotEmpty() } }
            .distinct()

        var unlinkedCount = 0
        if (pathsToUnlink.isNotEmpty() && cleanUid.isNotEmpty()) {
            setState(AccountDeletionUiState(phase = AccountDeletionPhase.DELETING_LINKS))
            for (docPath in pathsToUnlink) {
                when (unlinkChild(docPath, cleanUid)) {
                    UnlinkWriteResult.Success -> {
                        unlinkedCount += 1
                    }
                    UnlinkWriteResult.Offline -> {
                        return setState(
                            AccountDeletionUiState(
                                phase = AccountDeletionPhase.OFFLINE_BLOCKED,
                                errorKind = AccountDeletionErrorKind.OFFLINE,
                                unlinkedCount = unlinkedCount,
                            ),
                        )
                    }
                    UnlinkWriteResult.PermissionDenied -> {
                        crashReporter?.recordNonFatal(
                            IllegalStateException("Account delete stopped: unlink denied"),
                            "account_delete_unlink",
                        )
                        return setState(
                            AccountDeletionUiState(
                                phase = AccountDeletionPhase.ERROR,
                                errorKind = AccountDeletionErrorKind.UNLINK_PERMISSION_DENIED,
                                unlinkedCount = unlinkedCount,
                            ),
                        )
                    }
                    UnlinkWriteResult.Error -> {
                        crashReporter?.recordNonFatal(
                            IllegalStateException("Account delete stopped: unlink error"),
                            "account_delete_unlink",
                        )
                        return setState(
                            AccountDeletionUiState(
                                phase = AccountDeletionPhase.ERROR,
                                errorKind = AccountDeletionErrorKind.UNLINK_FAILED,
                                unlinkedCount = unlinkedCount,
                            ),
                        )
                    }
                }
            }
        }

        setState(
            AccountDeletionUiState(
                phase = AccountDeletionPhase.DELETING_AUTH,
                unlinkedCount = unlinkedCount,
            ),
        )
        var authResult = authGateway.deleteCurrentUser()
        if (authResult is AuthDeleteResult.RequiresRecentLogin) {
            if (activityContext == null) {
                return setState(
                    AccountDeletionUiState(
                        phase = AccountDeletionPhase.REQUIRES_REAUTH,
                        errorKind = AccountDeletionErrorKind.REAUTH_CANCELLED,
                        unlinkedCount = unlinkedCount,
                    ),
                )
            }
            setState(
                AccountDeletionUiState(
                    phase = AccountDeletionPhase.REAUTHENTICATING,
                    unlinkedCount = unlinkedCount,
                ),
            )
            when (authGateway.reauthenticateWithGoogle(activityContext)) {
                is SignInResult.Success -> {
                    setState(
                        AccountDeletionUiState(
                            phase = AccountDeletionPhase.DELETING_AUTH,
                            unlinkedCount = unlinkedCount,
                        ),
                    )
                    authResult = authGateway.deleteCurrentUser()
                }
                SignInResult.Cancelled -> {
                    return setState(
                        AccountDeletionUiState(
                            phase = AccountDeletionPhase.REQUIRES_REAUTH,
                            errorKind = AccountDeletionErrorKind.REAUTH_CANCELLED,
                            unlinkedCount = unlinkedCount,
                        ),
                    )
                }
                SignInResult.NoInternet -> {
                    return setState(
                        AccountDeletionUiState(
                            phase = AccountDeletionPhase.OFFLINE_BLOCKED,
                            errorKind = AccountDeletionErrorKind.OFFLINE,
                            unlinkedCount = unlinkedCount,
                        ),
                    )
                }
                SignInResult.NotConfigured,
                SignInResult.NoAccount,
                SignInResult.ConfigOrSha1,
                is SignInResult.Unknown,
                -> {
                    return setState(
                        AccountDeletionUiState(
                            phase = AccountDeletionPhase.REQUIRES_REAUTH,
                            errorKind = AccountDeletionErrorKind.REAUTH_FAILED,
                            unlinkedCount = unlinkedCount,
                        ),
                    )
                }
            }
        }

        return when (authResult) {
            AuthDeleteResult.Success -> clearLocalAndComplete(
                unlinkedCount = unlinkedCount,
                completedDemoOnly = false,
            )
            AuthDeleteResult.RequiresRecentLogin -> setState(
                AccountDeletionUiState(
                    phase = AccountDeletionPhase.REQUIRES_REAUTH,
                    errorKind = AccountDeletionErrorKind.REAUTH_CANCELLED,
                    unlinkedCount = unlinkedCount,
                ),
            )
            AuthDeleteResult.NoInternet -> setState(
                AccountDeletionUiState(
                    phase = AccountDeletionPhase.OFFLINE_BLOCKED,
                    errorKind = AccountDeletionErrorKind.OFFLINE,
                    unlinkedCount = unlinkedCount,
                ),
            )
            is AuthDeleteResult.Error -> {
                crashReporter?.recordNonFatal(
                    IllegalStateException("Auth delete failed: ${authResult.message ?: "unknown"}"),
                    "account_delete_auth",
                )
                setState(
                    AccountDeletionUiState(
                        phase = AccountDeletionPhase.ERROR,
                        errorKind = AccountDeletionErrorKind.AUTH_DELETE_FAILED,
                        unlinkedCount = unlinkedCount,
                    ),
                )
            }
        }
    }

    private suspend fun clearLocalAndComplete(
        unlinkedCount: Int,
        completedDemoOnly: Boolean,
    ): AccountDeletionUiState {
        setState(
            AccountDeletionUiState(
                phase = AccountDeletionPhase.CLEARING_LOCAL,
                unlinkedCount = unlinkedCount,
                completedDemoOnly = completedDemoOnly,
            ),
        )
        runCatching { clearUnreadStore() }
        runCatching { clearDiagnostics() }
        runCatching { preferences?.clearAllPreferences() }
        runCatching { clearSelectedChildPath() }
        runCatching { wipeFirestoreCache() }
        runCatching { authGateway.signOut() }
        return setState(
            AccountDeletionUiState(
                phase = AccountDeletionPhase.SUCCESS,
                errorKind = AccountDeletionErrorKind.NONE,
                unlinkedCount = unlinkedCount,
                completedDemoOnly = completedDemoOnly,
            ),
        )
    }

    private fun setState(next: AccountDeletionUiState): AccountDeletionUiState {
        _state.value = next
        return next
    }
}
