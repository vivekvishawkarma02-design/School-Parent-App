package com.example.parent.ui.state

import android.app.Activity
import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.parent.ads.AdMobInterstitialHost
import com.example.parent.ads.AdsController
import com.example.parent.auth.AuthManager
import com.example.parent.auth.AuthUser
import com.example.parent.auth.SignInResult
import com.example.parent.data.DataSourceProvider
import com.example.parent.data.ParentDataSource
import com.example.parent.data.PreferencesRepository
import com.example.parent.model.AppLanguage
import com.example.parent.model.AttendanceSummary
import com.example.parent.model.ChildSummary
import com.example.parent.model.DiaryEntry
import com.example.parent.model.ExamResult
import com.example.parent.model.FeesSummary
import com.example.parent.model.NoticeItem
import com.example.parent.model.ThemeMode
import com.example.parent.network.AndroidConnectivityMonitor
import com.example.parent.network.ConnectivityMonitor
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppScreen {
    SPLASH,
    SIGN_IN,
    MAIN,
}

enum class MainTab {
    HOME,
    ATTENDANCE,
    FEES,
    RESULTS,
    NOTICES,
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
    val selectedAttendanceMonth: String = AVAILABLE_MONTHS.last(),
    val attendanceByMonth: AttendanceSummary? = null,
    val fees: FeesSummary? = null,
    val results: List<ExamResult> = emptyList(),
    val notices: List<NoticeItem> = emptyList(),
    val diaryEntries: List<DiaryEntry> = emptyList(),
    val adsEnabled: Boolean = true,
    val bannerRefreshTick: Int = 0,
) {
    val selectedChild: ChildSummary?
        get() = children.getOrNull(selectedChildIndex)

    companion object {
        val AVAILABLE_MONTHS = listOf("2026-10", "2026-11", "2026-12")
    }
}

enum class SignInMessageType {
    NOT_CONFIGURED,
    CANCELLED,
    ERROR,
}

class ParentAppViewModel(application: Application) : AndroidViewModel(application) {

    private val dataSource: ParentDataSource = DataSourceProvider.create()
    private val preferences = PreferencesRepository(application)
    private val authManager = AuthManager(application)
    private val connectivityMonitor: ConnectivityMonitor = AndroidConnectivityMonitor(application)
    val adsController = AdsController()
    private val interstitialHost = AdMobInterstitialHost(
        context = application,
        adUnitId = adsController.interstitialAdUnitId,
    )

    private val _uiState = MutableStateFlow(
        ParentUiState(
            isOnline = connectivityMonitor.isOnline.value,
            isFirebaseConfigured = authManager.isFirebaseConfigured(),
        ),
    )
    val uiState: StateFlow<ParentUiState> = _uiState.asStateFlow()

    private var isBannerRouteVisible = false

    init {
        connectivityMonitor.start()
        interstitialHost.ensureInitialized()

        viewModelScope.launch {
            connectivityMonitor.isOnline.collect { online ->
                _uiState.update { it.copy(isOnline = online) }
            }
        }

        viewModelScope.launch {
            preferences.languageFlow.collect { lang ->
                _uiState.update { it.copy(language = lang) }
            }
        }

        viewModelScope.launch {
            preferences.themeModeFlow.collect { theme ->
                _uiState.update { it.copy(themeMode = theme) }
            }
        }

        viewModelScope.launch {
            adsController.adsEnabled.collect { enabled ->
                _uiState.update { it.copy(adsEnabled = enabled) }
            }
        }

        viewModelScope.launch {
            adsController.bannerRefreshTick.collect { tick ->
                _uiState.update { it.copy(bannerRefreshTick = tick) }
            }
        }

        adsController.startBannerRefreshLoop(
            scope = viewModelScope,
            isBannerVisible = { isBannerRouteVisible },
            isOnline = { _uiState.value.isOnline },
        )

        viewModelScope.launch {
            val existingUser = authManager.currentSignedInUser()
            delay(900L)
            if (existingUser != null) {
                _uiState.update {
                    it.copy(
                        currentUser = existingUser,
                        currentScreen = AppScreen.MAIN,
                    )
                }
                loadChildrenData()
            } else {
                _uiState.update {
                    it.copy(
                        currentScreen = AppScreen.SIGN_IN,
                        signInMessage = if (!it.isFirebaseConfigured) {
                            SignInMessageType.NOT_CONFIGURED
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }

    fun refreshConnectivity(): Boolean {
        val online = connectivityMonitor.refreshStatus()
        _uiState.update { it.copy(isOnline = online) }
        return online
    }

    fun setBannerRouteVisible(visible: Boolean) {
        isBannerRouteVisible = visible
    }

    fun signInWithGoogle(activityContext: Context) {
        if (!_uiState.value.isOnline || _uiState.value.isSigningIn) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSigningIn = true, signInMessage = null) }
            when (val result = authManager.signInWithGoogle(activityContext)) {
                is SignInResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSigningIn = false,
                            currentUser = result.user,
                            currentScreen = AppScreen.MAIN,
                        )
                    }
                    loadChildrenData()
                }
                SignInResult.NotConfigured -> {
                    _uiState.update {
                        it.copy(
                            isSigningIn = false,
                            signInMessage = SignInMessageType.NOT_CONFIGURED,
                        )
                    }
                }
                SignInResult.Cancelled -> {
                    _uiState.update {
                        it.copy(
                            isSigningIn = false,
                            signInMessage = SignInMessageType.CANCELLED,
                        )
                    }
                }
                is SignInResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSigningIn = false,
                            signInMessage = SignInMessageType.ERROR,
                        )
                    }
                }
            }
        }
    }

    fun enterDemoMode() {
        if (!_uiState.value.isOnline) return
        val demoUser = AuthUser(
            uid = "demo_parent",
            displayName = "अभिभावक (Demo)",
            email = "demo.parent@example.com",
            isDemoMode = true,
        )
        _uiState.update {
            it.copy(
                currentUser = demoUser,
                currentScreen = AppScreen.MAIN,
                currentTab = MainTab.HOME,
                signInMessage = null,
            )
        }
        viewModelScope.launch {
            loadChildrenData()
        }
    }

    fun signOut() {
        authManager.signOut()
        _uiState.update {
            it.copy(
                currentUser = null,
                currentScreen = AppScreen.SIGN_IN,
                currentTab = MainTab.HOME,
                children = emptyList(),
                signInMessage = if (!it.isFirebaseConfigured) {
                    SignInMessageType.NOT_CONFIGURED
                } else {
                    null
                },
            )
        }
    }

    fun selectTab(tab: MainTab) {
        _uiState.update { it.copy(currentTab = tab) }
    }

    fun selectChild(index: Int) {
        val currentChildren = _uiState.value.children
        if (index !in currentChildren.indices) return
        _uiState.update { it.copy(selectedChildIndex = index) }
        val childId = currentChildren[index].child.id
        viewModelScope.launch {
            loadSelectedChildDetails(childId, _uiState.value.selectedAttendanceMonth)
        }
    }

    fun shiftAttendanceMonth(delta: Int) {
        val months = ParentUiState.AVAILABLE_MONTHS
        val currentIdx = months.indexOf(_uiState.value.selectedAttendanceMonth)
        val nextIdx = (currentIdx + delta).coerceIn(0, months.lastIndex)
        if (nextIdx == currentIdx) return
        val nextMonth = months[nextIdx]
        _uiState.update { it.copy(selectedAttendanceMonth = nextMonth) }
        val childId = _uiState.value.selectedChild?.child?.id ?: return
        viewModelScope.launch {
            val summary = dataSource.attendance(childId, nextMonth)
            _uiState.update { it.copy(attendanceByMonth = summary) }
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            preferences.setLanguage(language)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferences.setThemeMode(mode)
        }
    }

    /**
     * Triggered ONLY after a user completes a discrete task (e.g., finished viewing a receipt
     * or marks card). Never during sign-in, offline dialog, or active work.
     */
    fun notifyTaskCompletedForInterstitial(activity: Activity?) {
        val state = _uiState.value
        val isSignIn = state.currentScreen != AppScreen.MAIN || state.isSigningIn
        val isOffline = !state.isOnline
        adsController.onTaskCompleted(
            isSignInFlow = isSignIn,
            isOfflineDialogVisible = isOffline,
            isTaskInProgress = false,
        ) {
            interstitialHost.showIfReady(activity)
        }
    }

    private suspend fun loadChildrenData() {
        val list = dataSource.children()
        val selectedIdx = _uiState.value.selectedChildIndex.coerceIn(0, (list.size - 1).coerceAtLeast(0))
        _uiState.update {
            it.copy(
                children = list,
                selectedChildIndex = selectedIdx,
            )
        }
        val childId = list.getOrNull(selectedIdx)?.child?.id ?: return
        loadSelectedChildDetails(childId, _uiState.value.selectedAttendanceMonth)
    }

    private suspend fun loadSelectedChildDetails(childId: String, month: String) {
        val attendance = dataSource.attendance(childId, month)
        val fees = dataSource.fees(childId)
        val results = dataSource.results(childId)
        val notices = dataSource.notices(childId)
        val diary = dataSource.diary(childId)
        _uiState.update {
            it.copy(
                attendanceByMonth = attendance,
                fees = fees,
                results = results,
                notices = notices,
                diaryEntries = diary,
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        connectivityMonitor.stop()
        adsController.stopBannerRefreshLoop()
    }
}
