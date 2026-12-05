package com.example.parent.ui.state

import android.app.Activity
import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.parent.BuildConfig
import com.example.parent.ads.AdMobInterstitialHost
import com.example.parent.ads.AdsController
import com.example.parent.auth.AuthGateway
import com.example.parent.auth.AuthManager
import com.example.parent.auth.AuthUser
import com.example.parent.auth.SignInResult
import com.example.parent.data.DataSourceProvider
import com.example.parent.data.FakeParentDataSource
import com.example.parent.data.ParentDataSource
import com.example.parent.data.ParentPreferences
import com.example.parent.data.PreferencesRepository
import com.example.parent.model.AppLanguage
import com.example.parent.model.AttendanceSummary
import com.example.parent.model.ChildSummary
import com.example.parent.model.DemoDataMode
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
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex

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
    val isRefreshing: Boolean = false,
    val isDebugBuild: Boolean = false,
    val demoDataMode: DemoDataMode = DemoDataMode.NORMAL,
    val adsEnabled: Boolean = true,
    val bannerRefreshTick: Int = 0,
) {
    val selectedChild: ChildSummary?
        get() = children.getOrNull(selectedChildIndex)

    companion object {
        val AVAILABLE_MONTHS = listOf("2026-10", "2026-11", "2026-12")
    }
}

class ParentAppViewModel(
    application: Application,
    private val dataSource: ParentDataSource,
    private val authGateway: AuthGateway,
    private val connectivityMonitor: ConnectivityMonitor,
    private val preferences: ParentPreferences?,
    val adsController: AdsController,
    private val interstitialHost: AdMobInterstitialHost?,
    private val splashDelayMs: Long,
    private val isDebugBuild: Boolean,
) : AndroidViewModel(application) {

    constructor(application: Application) : this(
        application = application,
        dataSource = DataSourceProvider.create(),
        authGateway = AuthManager(application),
        connectivityMonitor = AndroidConnectivityMonitor(application),
        preferences = PreferencesRepository(application),
        adsController = AdsController(),
        interstitialHost = AdMobInterstitialHost(
            context = application,
            adUnitId = BuildConfig.ADMOB_INTERSTITIAL_AD_UNIT_ID,
        ),
        splashDelayMs = 900L,
        isDebugBuild = BuildConfig.DEBUG,
    )

    private val _uiState = MutableStateFlow(
        ParentUiState(
            isOnline = connectivityMonitor.isOnline.value,
            isFirebaseConfigured = authGateway.isFirebaseConfigured(),
            isDebugBuild = isDebugBuild,
        ),
    )
    val uiState: StateFlow<ParentUiState> = _uiState.asStateFlow()

    private val signInMutex = Mutex()
    private var isBannerRouteVisible = false
    private var persistedChildId: String? = null

    init {
        connectivityMonitor.start()
        interstitialHost?.ensureInitialized()

        viewModelScope.launch {
            connectivityMonitor.isOnline.collect { online ->
                _uiState.update { it.copy(isOnline = online) }
            }
        }

        preferences?.let { prefs ->
            viewModelScope.launch {
                prefs.languageFlow.collect { lang ->
                    _uiState.update { it.copy(language = lang) }
                }
            }

            viewModelScope.launch {
                prefs.themeModeFlow.collect { theme ->
                    _uiState.update { it.copy(themeMode = theme) }
                }
            }

            viewModelScope.launch {
                prefs.selectedChildIdFlow.collect { savedId ->
                    persistedChildId = savedId
                }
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
            if (splashDelayMs > 0L) {
                delay(splashDelayMs)
            }
            val existingUser = authGateway.currentSignedInUser()
            if (existingUser != null) {
                _uiState.update {
                    it.copy(
                        currentUser = existingUser,
                        currentScreen = AppScreen.MAIN,
                        signInMessage = null,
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
        if (!_uiState.value.isOnline) {
            _uiState.update { it.copy(signInMessage = SignInMessageType.NO_INTERNET) }
            return
        }
        if (_uiState.value.isSigningIn || !signInMutex.tryLock()) return

        viewModelScope.launch {
            try {
                _uiState.update { it.copy(isSigningIn = true, signInMessage = null) }
                when (val result = authGateway.signInWithGoogle(activityContext)) {
                    is SignInResult.Success -> {
                        _uiState.update {
                            it.copy(
                                isSigningIn = false,
                                currentUser = result.user,
                                currentScreen = AppScreen.MAIN,
                                currentTab = MainTab.HOME,
                                signInMessage = null,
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
                    SignInResult.NoInternet -> {
                        _uiState.update {
                            it.copy(
                                isSigningIn = false,
                                signInMessage = SignInMessageType.NO_INTERNET,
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
                    SignInResult.NoAccount -> {
                        _uiState.update {
                            it.copy(
                                isSigningIn = false,
                                signInMessage = SignInMessageType.NO_ACCOUNT,
                            )
                        }
                    }
                    SignInResult.ConfigOrSha1 -> {
                        _uiState.update {
                            it.copy(
                                isSigningIn = false,
                                signInMessage = SignInMessageType.CONFIG_OR_SHA1,
                            )
                        }
                    }
                    is SignInResult.Unknown -> {
                        _uiState.update {
                            it.copy(
                                isSigningIn = false,
                                signInMessage = SignInMessageType.UNKNOWN,
                            )
                        }
                    }
                }
            } finally {
                if (signInMutex.isLocked) {
                    signInMutex.unlock()
                }
            }
        }
    }

    fun enterDemoMode() {
        if (!isDebugBuild || !_uiState.value.isOnline || _uiState.value.isSigningIn) return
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
        viewModelScope.launch {
            authGateway.signOut()
            (dataSource as? FakeParentDataSource)?.debugDataMode = DemoDataMode.NORMAL
            _uiState.update {
                it.copy(
                    currentUser = null,
                    currentScreen = AppScreen.SIGN_IN,
                    currentTab = MainTab.HOME,
                    isSigningIn = false,
                    children = emptyList(),
                    selectedChildIndex = 0,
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
                    isRefreshing = false,
                    demoDataMode = DemoDataMode.NORMAL,
                    signInMessage = if (!it.isFirebaseConfigured) {
                        SignInMessageType.NOT_CONFIGURED
                    } else {
                        null
                    },
                )
            }
        }
    }

    fun selectTab(tab: MainTab) {
        _uiState.update { it.copy(currentTab = tab) }
    }

    fun selectChild(index: Int) {
        val currentChildren = _uiState.value.children
        if (index !in currentChildren.indices) return
        val childId = currentChildren[index].child.id
        persistedChildId = childId
        _uiState.update { it.copy(selectedChildIndex = index) }
        viewModelScope.launch {
            preferences?.setSelectedChildId(childId)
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
        if (_uiState.value.demoDataMode == DemoDataMode.LOADING) {
            _uiState.update { it.copy(attendanceState = ScreenDataState.Loading) }
            return
        }
        val childId = _uiState.value.selectedChild?.child?.id ?: return
        viewModelScope.launch {
            loadAttendanceForMonth(childId, nextMonth)
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            preferences?.setLanguage(language)
            _uiState.update { it.copy(language = language) }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferences?.setThemeMode(mode)
            _uiState.update { it.copy(themeMode = mode) }
        }
    }

    fun setDemoDataMode(mode: DemoDataMode) {
        if (!isDebugBuild) return
        (dataSource as? FakeParentDataSource)?.debugDataMode = mode
        _uiState.update { it.copy(demoDataMode = mode) }
        if (mode == DemoDataMode.LOADING) {
            setAllSectionsLoading()
            return
        }
        viewModelScope.launch {
            loadChildrenData()
        }
    }

    fun refreshData() {
        if (_uiState.value.demoDataMode == DemoDataMode.LOADING) {
            setAllSectionsLoading()
            _uiState.update { it.copy(isRefreshing = false) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            loadChildrenData()
            _uiState.update { it.copy(isRefreshing = false) }
        }
    }

    fun retryLoad() {
        if (_uiState.value.demoDataMode == DemoDataMode.LOADING) {
            setAllSectionsLoading()
            return
        }
        viewModelScope.launch {
            setAllSectionsLoading()
            loadChildrenData()
        }
    }

    fun notifyTaskCompletedForInterstitial(activity: Activity?) {
        val state = _uiState.value
        val isSignIn = state.currentScreen != AppScreen.MAIN || state.isSigningIn
        val isOffline = !state.isOnline
        adsController.onTaskCompleted(
            isSignInFlow = isSignIn,
            isOfflineDialogVisible = isOffline,
            isTaskInProgress = false,
        ) {
            interstitialHost?.showIfReady(activity)
        }
    }

    private fun setAllSectionsLoading() {
        _uiState.update {
            it.copy(
                childrenState = ScreenDataState.Loading,
                attendanceState = ScreenDataState.Loading,
                feesState = ScreenDataState.Loading,
                resultsState = ScreenDataState.Loading,
                noticesState = ScreenDataState.Loading,
                diaryState = ScreenDataState.Loading,
            )
        }
    }

    private suspend fun loadChildrenData() {
        if (_uiState.value.demoDataMode == DemoDataMode.LOADING) {
            setAllSectionsLoading()
            return
        }
        setAllSectionsLoading()

        val savedId = persistedChildId ?: preferences?.selectedChildIdFlow?.firstOrNull()
        persistedChildId = savedId

        val listResult = runCatching { dataSource.children() }
        val list = listResult.getOrElse {
            _uiState.update {
                it.copy(
                    children = emptyList(),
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
            }
            return
        }

        if (list.isEmpty()) {
            _uiState.update {
                it.copy(
                    children = emptyList(),
                    selectedChildIndex = 0,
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
            }
            return
        }

        val matchedIdx = savedId?.let { id ->
            list.indexOfFirst { it.child.id == id }.takeIf { it >= 0 }
        }
        val selectedIdx = matchedIdx
            ?: _uiState.value.selectedChildIndex.coerceIn(0, (list.size - 1).coerceAtLeast(0))
        val childId = list[selectedIdx].child.id

        _uiState.update {
            it.copy(
                children = list,
                selectedChildIndex = selectedIdx,
                childrenState = ScreenDataState.Content(list),
            )
        }
        loadSelectedChildDetails(childId, _uiState.value.selectedAttendanceMonth)
    }

    private suspend fun loadSelectedChildDetails(childId: String, month: String) {
        if (_uiState.value.demoDataMode == DemoDataMode.LOADING) {
            setAllSectionsLoading()
            return
        }
        loadAttendanceForMonth(childId, month)

        val feesResult = runCatching { dataSource.fees(childId) }
        val feesState = feesResult.fold(
            onSuccess = { summary ->
                if (summary.receipts.isEmpty() && summary.pendingAmountInr == 0 && summary.paidTotalInr == 0) {
                    ScreenDataState.Empty
                } else {
                    ScreenDataState.Content(summary)
                }
            },
            onFailure = { ScreenDataState.Error },
        )

        val resultsResult = runCatching { dataSource.results(childId) }
        val resultsState = resultsResult.fold(
            onSuccess = { items ->
                if (items.isEmpty()) ScreenDataState.Empty else ScreenDataState.Content(items)
            },
            onFailure = { ScreenDataState.Error },
        )

        val noticesResult = runCatching { dataSource.notices(childId) }
        val noticesState = noticesResult.fold(
            onSuccess = { items ->
                if (items.isEmpty()) ScreenDataState.Empty else ScreenDataState.Content(items)
            },
            onFailure = { ScreenDataState.Error },
        )

        val diaryResult = runCatching { dataSource.diary(childId) }
        val diaryState = diaryResult.fold(
            onSuccess = { items ->
                if (items.isEmpty()) ScreenDataState.Empty else ScreenDataState.Content(items)
            },
            onFailure = { ScreenDataState.Error },
        )

        _uiState.update {
            it.copy(
                fees = feesResult.getOrNull(),
                feesState = feesState,
                results = resultsResult.getOrDefault(emptyList()),
                resultsState = resultsState,
                notices = noticesResult.getOrDefault(emptyList()),
                noticesState = noticesState,
                diaryEntries = diaryResult.getOrDefault(emptyList()),
                diaryState = diaryState,
            )
        }
    }

    private suspend fun loadAttendanceForMonth(childId: String, month: String) {
        val result = runCatching { dataSource.attendance(childId, month) }
        val state = result.fold(
            onSuccess = { summary ->
                if (summary.days.isEmpty()) ScreenDataState.Empty else ScreenDataState.Content(summary)
            },
            onFailure = { ScreenDataState.Error },
        )
        _uiState.update {
            it.copy(
                attendanceByMonth = result.getOrNull(),
                attendanceState = state,
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        connectivityMonitor.stop()
        adsController.stopBannerRefreshLoop()
    }
}
