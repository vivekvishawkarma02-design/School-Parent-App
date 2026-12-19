package com.example.parent.ui.state

import com.example.parent.BuildConfig
import com.example.parent.ads.DebugConsentGeography
import com.example.parent.auth.AuthUser
import com.example.parent.data.AccountDeletionUiState
import com.example.parent.data.DataErrorKind
import com.example.parent.data.LegalSupportConfig
import com.example.parent.data.PreparedLinkConfirmation
import com.example.parent.model.AppLanguage
import com.example.parent.model.AttendanceSummary
import com.example.parent.model.ChildSummary
import com.example.parent.model.DebugDataSourceOverride
import com.example.parent.model.DemoDataMode
import com.example.parent.model.DiaryEntry
import com.example.parent.model.ExamResult
import com.example.parent.model.FeesSummary
import com.example.parent.model.NoticeItem
import com.example.parent.model.ThemeMode
import com.example.parent.security.AppLockUiState

enum class AppScreen {
    SPLASH,
    SIGN_IN,
    MAIN,
}

enum class MainTab {
    HOME,
    LEARNING,
    ATTENDANCE,
    FEES,
    RESULTS,
    NOTICES,
}

enum class SignInMessageType {
    NOT_CONFIGURED,
    NO_INTERNET,
    CANCELLED,
    NO_ACCOUNT,
    CONFIG_OR_SHA1,
    UNKNOWN,
}

sealed interface ScreenDataState<out T> {
    data object Loading : ScreenDataState<Nothing>
    data object Empty : ScreenDataState<Nothing>
    data class Content<T>(val data: T) : ScreenDataState<T>
    data object Error : ScreenDataState<Nothing>
}

data class ParentUiState(
    val currentScreen: AppScreen = AppScreen.SPLASH,
    val currentTab: MainTab = MainTab.HOME,
    val isOnline: Boolean = true,
    val language: AppLanguage = AppLanguage.HINDI,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val isFirebaseConfigured: Boolean = false,
    val isSigningIn: Boolean = false,
    val signInMessage: SignInMessageType? = null,
    val currentUser: AuthUser? = null,
    val children: List<ChildSummary> = emptyList(),
    val selectedChildIndex: Int = 0,
    val availableAttendanceMonths: List<String> = AVAILABLE_MONTHS,
    val selectedAttendanceMonth: String = AVAILABLE_MONTHS.last(),
    val attendanceByMonth: AttendanceSummary? = null,
    val fees: FeesSummary? = null,
    val results: List<ExamResult> = emptyList(),
    val notices: List<NoticeItem> = emptyList(),
    val diaryEntries: List<DiaryEntry> = emptyList(),
    val childrenState: ScreenDataState<List<ChildSummary>> = ScreenDataState.Loading,
    val attendanceState: ScreenDataState<AttendanceSummary> = ScreenDataState.Loading,
    val feesState: ScreenDataState<FeesSummary> = ScreenDataState.Loading,
    val resultsState: ScreenDataState<List<ExamResult>> = ScreenDataState.Loading,
    val noticesState: ScreenDataState<List<NoticeItem>> = ScreenDataState.Loading,
    val diaryState: ScreenDataState<List<DiaryEntry>> = ScreenDataState.Loading,
    val dataErrorKind: DataErrorKind = DataErrorKind.GENERIC,
    val hasUnlinkedChildNotice: Boolean = false,
    val requiresAppUpdate: Boolean = false,
    val isUsingFirestore: Boolean = false,
    val isFromCache: Boolean = false,
    val isRefreshing: Boolean = false,
    val isFirstLoadPending: Boolean = false,
    val isDebugBuild: Boolean = false,
    val demoDataMode: DemoDataMode = DemoDataMode.NORMAL,
    val debugDataSourceOverride: DebugDataSourceOverride = DebugDataSourceOverride.AUTO,
    val showAddChildDialog: Boolean = false,
    val linkCodeInput: String = "",
    val isLinkingChild: Boolean = false,
    val linkCodeError: String? = null,
    val linkWrongAttempts: Int = 0,
    val linkCooldownUntilMs: Long = 0L,
    val linkCooldownRemainingMinutes: Int = 0,
    val pendingLinkConfirmation: PreparedLinkConfirmation? = null,
    val selfUnlinkSupported: Boolean = true,
    val adsEnabled: Boolean = true,
    val bannerAdsEnabled: Boolean = true,
    val canRequestAds: Boolean = true,
    val isPrivacyOptionsRequired: Boolean = false,
    val debugConsentGeography: DebugConsentGeography = DebugConsentGeography.DISABLED,
    val bannerRefreshTick: Int = 0,
    val appLock: AppLockUiState = AppLockUiState(),
    val appLockEnrollmentHelpVisible: Boolean = false,
    val crashReportsEnabled: Boolean = BuildConfig.CRASHLYTICS_ENABLED_BY_DEFAULT,
    val legalSupportConfig: LegalSupportConfig = LegalSupportConfig(),
    val accountDeletion: AccountDeletionUiState = AccountDeletionUiState(),
) {
    val selectedChild: ChildSummary?
        get() = children.getOrNull(selectedChildIndex)

    val isDemoSession: Boolean
        get() = !isUsingFirestore || currentUser?.isDemoMode == true

    companion object {
        val AVAILABLE_MONTHS = listOf("2026-10", "2026-11", "2026-12")
    }
}
