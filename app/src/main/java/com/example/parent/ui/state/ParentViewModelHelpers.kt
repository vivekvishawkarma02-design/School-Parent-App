package com.example.parent.ui.state

import android.app.Application
import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import com.example.parent.BuildConfig
import com.example.parent.R
import com.example.parent.auth.AuthGateway
import com.example.parent.data.DataErrorKind
import com.example.parent.data.FeatureFlagsGateway
import com.example.parent.data.ParentPreferences
import com.example.parent.data.LinkChildOutcome
import com.example.parent.data.ParentAppCheckManager
import com.example.parent.data.ParentDataSource
import com.example.parent.data.PrepareLinkOutcome
import com.example.parent.data.SwitchableParentDataSource
import com.example.parent.diagnostics.CrashReporter
import com.example.parent.diagnostics.LastSyncTracker
import com.example.parent.diagnostics.MaskedErrorLogRegistry
import com.example.parent.model.AppLanguage
import com.example.parent.model.ChildSummary
import com.example.parent.model.DebugDataSourceOverride
import com.example.parent.model.DemoDataMode
import java.util.Locale

@StringRes
internal fun prepareOutcomeErrorRes(outcome: PrepareLinkOutcome): Int = when (outcome) {
    PrepareLinkOutcome.BareLegacyCode -> R.string.link_child_error_bare_legacy
    PrepareLinkOutcome.InvalidFormat -> R.string.link_child_error_invalid_format
    PrepareLinkOutcome.AmbiguousCharacters -> R.string.link_child_error_ambiguous
    PrepareLinkOutcome.NotFound -> R.string.link_child_error_not_found
    PrepareLinkOutcome.CodePermissionDenied -> R.string.link_child_error_code_permission
    PrepareLinkOutcome.NotConfigured -> R.string.link_error_school_setup_incomplete
    PrepareLinkOutcome.Expired -> R.string.link_child_error_expired
    PrepareLinkOutcome.Revoked -> R.string.link_child_error_revoked
    PrepareLinkOutcome.AlreadyUsed -> R.string.link_child_error_used
    PrepareLinkOutcome.AlreadyLinked -> R.string.link_child_error_already_linked
    PrepareLinkOutcome.TooManyGuardians -> R.string.link_child_error_too_many_guardians
    PrepareLinkOutcome.ChildLeftOrInactive -> R.string.link_child_error_child_left
    PrepareLinkOutcome.Offline -> R.string.link_child_error_offline
    PrepareLinkOutcome.PermissionDenied -> R.string.link_child_error_permission
    PrepareLinkOutcome.GenericError,
    is PrepareLinkOutcome.ReadyToConfirm,
    is PrepareLinkOutcome.RateLimited,
    -> R.string.feedback_generic_error
}

@StringRes
internal fun redeemOutcomeErrorRes(outcome: LinkChildOutcome): Int = when (outcome) {
    LinkChildOutcome.TooManyGuardians -> R.string.link_child_error_too_many_guardians
    LinkChildOutcome.BatchPermissionDenied -> R.string.link_child_error_batch_permission
    LinkChildOutcome.Offline -> R.string.link_child_error_offline
    LinkChildOutcome.PermissionDenied -> R.string.link_child_error_permission
    LinkChildOutcome.GenericError,
    is LinkChildOutcome.Success,
    -> R.string.feedback_generic_error
}

internal fun ParentUiState.withAllSectionsLoading(): ParentUiState = copy(
    childrenState = ScreenDataState.Loading,
    attendanceState = ScreenDataState.Loading,
    feesState = ScreenDataState.Loading,
    resultsState = ScreenDataState.Loading,
    noticesState = ScreenDataState.Loading,
    diaryState = ScreenDataState.Loading,
)

internal fun ParentUiState.withChildrenErrorState(
    kind: DataErrorKind,
    isUnlinked: Boolean = false,
): ParentUiState = copy(
    children = emptyList(),
    requiresAppUpdate = false,
    isFromCache = false,
    isFirstLoadPending = false,
    dataErrorKind = kind,
    hasUnlinkedChildNotice = isUnlinked,
    childrenState = ScreenDataState.Error,
    attendanceByMonth = null,
    attendanceState = ScreenDataState.Error,
    fees = null,
    feesState = ScreenDataState.Error,
    results = emptyList(),
    resultsState = ScreenDataState.Error,
    notices = emptyList(),
    noticesState = ScreenDataState.Error,
    diaryEntries = emptyList(),
    diaryState = ScreenDataState.Error,
)

internal fun ParentUiState.withRequiresUpdateState(isFromCache: Boolean): ParentUiState = copy(
    children = emptyList(),
    requiresAppUpdate = true,
    isFromCache = isFromCache,
    isFirstLoadPending = false,
    dataErrorKind = DataErrorKind.GENERIC,
    hasUnlinkedChildNotice = false,
    attendanceByMonth = null,
    fees = null,
    results = emptyList(),
    notices = emptyList(),
    diaryEntries = emptyList(),
)

internal fun ParentUiState.withEmptyChildrenState(
    isFromCache: Boolean,
    isUnlinked: Boolean = false,
): ParentUiState = copy(
    children = emptyList(),
    selectedChildIndex = 0,
    requiresAppUpdate = false,
    isFromCache = isFromCache,
    isFirstLoadPending = false,
    dataErrorKind = DataErrorKind.GENERIC,
    hasUnlinkedChildNotice = isUnlinked,
    childrenState = ScreenDataState.Empty,
    attendanceByMonth = null,
    attendanceState = ScreenDataState.Empty,
    fees = null,
    feesState = ScreenDataState.Empty,
    results = emptyList(),
    resultsState = ScreenDataState.Empty,
    notices = emptyList(),
    noticesState = ScreenDataState.Empty,
    diaryEntries = emptyList(),
    diaryState = ScreenDataState.Empty,
)

internal fun ParentUiState.withAppliedChildSelection(
    children: List<ChildSummary>,
    selectedIndex: Int,
    availableMonths: List<String>,
    monthKey: String,
    isFromCache: Boolean,
): ParentUiState {
    val chosen = children[selectedIndex]
    val attendance = chosen.monthlyAttendance[monthKey] ?: chosen.attendanceSummary
    val fees = chosen.feesSummary
    val results = chosen.results
    val notices = chosen.latestNotices
    val diary = chosen.diaryEntries
    return copy(
        children = children,
        selectedChildIndex = selectedIndex,
        availableAttendanceMonths = availableMonths,
        selectedAttendanceMonth = monthKey,
        requiresAppUpdate = false,
        isFromCache = isFromCache,
        isFirstLoadPending = false,
        dataErrorKind = DataErrorKind.GENERIC,
        hasUnlinkedChildNotice = false,
        childrenState = ScreenDataState.Content(children),
        attendanceByMonth = attendance,
        attendanceState = if (!attendance.hasAnyData) {
            ScreenDataState.Empty
        } else {
            ScreenDataState.Content(attendance)
        },
        fees = fees,
        feesState = if (!fees.hasAnyFeeData) ScreenDataState.Empty else ScreenDataState.Content(fees),
        results = results,
        resultsState = if (results.isEmpty()) ScreenDataState.Empty else ScreenDataState.Content(results),
        notices = notices,
        noticesState = if (notices.isEmpty()) ScreenDataState.Empty else ScreenDataState.Content(notices),
        diaryEntries = diary,
        diaryState = if (diary.isEmpty()) ScreenDataState.Empty else ScreenDataState.Content(diary),
    )
}

internal fun Application.localizedString(language: AppLanguage, @StringRes resId: Int): String {
    val config = Configuration(resources.configuration).apply {
        setLocale(Locale.forLanguageTag(language.code))
    }
    return createConfigurationContext(config).getString(resId)
}

internal fun Application.localizedFormattedString(
    language: AppLanguage,
    @StringRes resId: Int,
    vararg args: Any,
): String {
    val config = Configuration(resources.configuration).apply {
        setLocale(Locale.forLanguageTag(language.code))
    }
    return createConfigurationContext(config).getString(resId, *args)
}

internal fun ParentUiState.withSignedOutReset(isFirebaseConfigured: Boolean): ParentUiState = copy(
    currentUser = null,
    currentScreen = AppScreen.SIGN_IN,
    currentTab = MainTab.HOME,
    isSigningIn = false,
    children = emptyList(),
    selectedChildIndex = 0,
    availableAttendanceMonths = ParentUiState.AVAILABLE_MONTHS,
    selectedAttendanceMonth = ParentUiState.AVAILABLE_MONTHS.last(),
    attendanceByMonth = null,
    fees = null,
    results = emptyList(),
    notices = emptyList(),
    diaryEntries = emptyList(),
    childrenState = ScreenDataState.Loading,
    attendanceState = ScreenDataState.Loading,
    feesState = ScreenDataState.Loading,
    resultsState = ScreenDataState.Loading,
    noticesState = ScreenDataState.Loading,
    diaryState = ScreenDataState.Loading,
    dataErrorKind = DataErrorKind.GENERIC,
    hasUnlinkedChildNotice = false,
    requiresAppUpdate = false,
    isFromCache = false,
    isRefreshing = false,
    isFirstLoadPending = false,
    demoDataMode = DemoDataMode.NORMAL,
    showAddChildDialog = false,
    linkCodeInput = "",
    isLinkingChild = false,
    linkCodeError = null,
    pendingLinkConfirmation = null,
    selfUnlinkSupported = true,
    appLock = com.example.parent.security.AppLockUiState(),
    appLockEnrollmentHelpVisible = false,
    accountDeletion = com.example.parent.data.AccountDeletionUiState(),
    signInMessage = if (!isFirebaseConfigured) SignInMessageType.NOT_CONFIGURED else null,
)

internal suspend fun applyRemoteFeatureFlags(
    context: android.content.Context,
    gateway: FeatureFlagsGateway,
    isDebugBuild: Boolean,
    crashReporter: CrashReporter?,
): com.example.parent.data.FeatureFlagsSnapshot {
    val fallback = com.example.parent.data.FeatureFlagsSnapshot(
        useFirestore = BuildConfig.USE_FIRESTORE_DATA_SOURCE,
        appCheckEnabled = com.example.parent.data.RemoteConfigDefaults.DEFAULT_APP_CHECK_ENABLED,
        fetchSucceeded = false,
    )
    val snapshot = runCatching { gateway.fetchFlagsSnapshot() }
        .getOrElse { err ->
            crashReporter?.recordNonFatal(err, "remote_feature_flags")
            return fallback
        }
    if (!snapshot.fetchSucceeded) {
        crashReporter?.recordNonFatal(
            IllegalStateException(snapshot.errorMessage ?: "remote_config_fetch_failed"),
            "remote_feature_flags",
        )
    }
    ParentAppCheckManager.initializeIfEnabled(
        context = context,
        enabled = snapshot.appCheckEnabled,
        isDebugBuild = isDebugBuild,
        crashReporter = crashReporter,
    )
    return snapshot
}

internal suspend fun loadAttendanceStateForChild(
    dataSource: com.example.parent.data.ParentDataSource,
    childId: String,
    month: String,
    crashReporter: CrashReporter?,
): Pair<com.example.parent.model.AttendanceSummary?, ScreenDataState<com.example.parent.model.AttendanceSummary>> {
    val result = runCatching { dataSource.attendance(childId, month) }
    result.exceptionOrNull()?.let { err ->
        crashReporter?.recordNonFatal(err, "attendance_load")
    }
    val state = result.fold(
        onSuccess = { summary ->
            if (!summary.hasAnyData) ScreenDataState.Empty else ScreenDataState.Content(summary)
        },
        onFailure = { ScreenDataState.Error },
    )
    return result.getOrNull() to state
}

internal fun resolveTargetUseFirestore(
    dataSource: ParentDataSource,
    isDemoUser: Boolean,
    isDebugBuild: Boolean,
    remoteUseFirestoreFlag: Boolean,
    debugOverride: DebugDataSourceOverride,
): Boolean {
    if (isDemoUser) return false
    if (dataSource !is SwitchableParentDataSource) return dataSource.isFirestoreBacked
    val base = remoteUseFirestoreFlag
    if (!isDebugBuild) return base
    return when (debugOverride) {
        DebugDataSourceOverride.AUTO -> base
        DebugDataSourceOverride.FAKE -> false
        DebugDataSourceOverride.FIRESTORE -> true
    }
}

internal fun ParentUiState.hasLinkedChildHistory(persistedChildId: String?): Boolean =
    children.isNotEmpty() || !persistedChildId.isNullOrBlank() || hasUnlinkedChildNotice

internal fun ParentUiState.recordLoadErrorAndMapState(
    kind: DataErrorKind,
    persistedChildId: String?,
): ParentUiState {
    val errCode = MaskedErrorLogRegistry.dataErrorCode(kind)
    MaskedErrorLogRegistry.record(errCode, "data", kind.name.lowercase().replace('_', ' '))
    val isUnlinked = kind == DataErrorKind.PERMISSION_DENIED && hasLinkedChildHistory(persistedChildId)
    return withChildrenErrorState(kind, isUnlinked)
}

internal fun ParentUiState.recordFreshServerSyncIfEligible(
    hasChildren: Boolean,
    isFromCache: Boolean,
    nowMs: Long,
) {
    if (hasChildren && !isFromCache && !isDemoSession && isUsingFirestore) {
        LastSyncTracker.record(nowMs)
    }
}

internal const val KEY_SELECTED_ATTENDANCE_MONTH = "parent_selected_attendance_month"

internal fun restoreSavedAttendanceMonth(savedStateHandle: SavedStateHandle): String =
    savedStateHandle.get<String>(KEY_SELECTED_ATTENDANCE_MONTH)
        ?.takeIf { it in ParentUiState.AVAILABLE_MONTHS || Regex("""\d{4}-\d{2}""").matches(it) }
        ?: ParentUiState.AVAILABLE_MONTHS.last()

internal suspend fun executeSignOutSequence(
    preferences: ParentPreferences?,
    authGateway: AuthGateway,
    wipeFirestoreCache: suspend () -> Unit,
    onFinalize: () -> Unit,
) {
    runCatching { preferences?.clearSelectedChildId() }
    runCatching { preferences?.clearAllPreferences() }
    runCatching { wipeFirestoreCache() }
    runCatching { authGateway.signOut() }
    onFinalize()
}

internal data class ResolvedChildSelection(
    val selectedIndex: Int,
    val availableMonths: List<String>,
    val targetMonth: String,
)

internal fun resolveChildSelection(
    list: List<ChildSummary>,
    persistedChildId: String?,
    currentSelectedIndex: Int,
    currentAttendanceMonth: String,
): ResolvedChildSelection {
    val matchedIdx = persistedChildId?.let { saved ->
        list.indexOfFirst { it.child.id == saved }.takeIf { it >= 0 }
    }
    val selectedIdx = matchedIdx
        ?: currentSelectedIndex.coerceIn(0, (list.size - 1).coerceAtLeast(0))
    val monthKeys = list[selectedIdx].monthlyAttendance.keys.sorted()
    val months = if (monthKeys.isNotEmpty()) monthKeys else ParentUiState.AVAILABLE_MONTHS
    val targetMonth = if (currentAttendanceMonth in months) {
        currentAttendanceMonth
    } else {
        months.lastOrNull() ?: ParentUiState.AVAILABLE_MONTHS.last()
    }
    return ResolvedChildSelection(selectedIdx, months, targetMonth)
}

internal fun resolveUnlinkedChildBusKey(
    children: List<ChildSummary>,
    unlinkedChild: com.example.parent.model.ChildProfile,
): String {
    val busKey = unlinkedChild.transport?.busKey.orEmpty().trim()
    val orgId = unlinkedChild.orgId.trim()
    if (busKey.isEmpty() || orgId.isEmpty()) return ""
    val stillUsedBySibling = children.any {
        it.child.id != unlinkedChild.id &&
            it.child.orgId.trim() == orgId &&
            it.child.transport?.busKey.orEmpty().trim() == busKey
    }
    return if (stillUsedBySibling) "" else busKey
}

