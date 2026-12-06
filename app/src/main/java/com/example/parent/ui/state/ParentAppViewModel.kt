package com.example.parent.ui.state

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.parent.BuildConfig
import com.example.parent.R
import com.example.parent.ads.AdConsentGateway
import com.example.parent.ads.AdMobInterstitialHost
import com.example.parent.ads.AdsController
import com.example.parent.ads.DebugConsentGeography
import com.example.parent.ads.FirebaseRemoteAdsConfigGateway
import com.example.parent.ads.RemoteAdsConfigGateway
import com.example.parent.ads.UmpAdConsentManager
import com.example.parent.auth.AuthGateway
import com.example.parent.auth.AuthManager
import com.example.parent.auth.AuthUser
import com.example.parent.auth.SignInResult
import com.example.parent.data.DataErrorKind
import com.example.parent.data.DataSourceProvider
import com.example.parent.data.FakeParentDataSource
import com.example.parent.data.FirestoreParentDataSource
import com.example.parent.data.ParentChildrenLoadState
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
import com.example.parent.ui.feedback.FeedbackController
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import java.util.Locale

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
    val requiresAppUpdate: Boolean = false,
    val isUsingFirestore: Boolean = false,
    val isRefreshing: Boolean = false,
    val isDebugBuild: Boolean = false,
    val demoDataMode: DemoDataMode = DemoDataMode.NORMAL,
    val adsEnabled: Boolean = true,
    val bannerAdsEnabled: Boolean = true,
    val canRequestAds: Boolean = true,
    val isPrivacyOptionsRequired: Boolean = false,
    val debugConsentGeography: DebugConsentGeography = DebugConsentGeography.DISABLED,
    val bannerRefreshTick: Int = 0,
) {
    val selectedChild: ChildSummary?
        get() = children.getOrNull(selectedChildIndex)

    val isDemoSession: Boolean
        get() = !isUsingFirestore || currentUser?.isDemoMode == true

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
    private val remoteAdsConfigGateway: RemoteAdsConfigGateway? = null,
    private val adConsentGateway: AdConsentGateway? = null,
) : AndroidViewModel(application) {

    constructor(application: Application) : this(
        application = application,
        dataSource = DataSourceProvider.create(),
        authGateway = AuthManager(application),
        connectivityMonitor = AndroidConnectivityMonitor(application),
        preferences = PreferencesRepository(application),
        adsController = AdsController(initialConsentGranted = false),
        interstitialHost = AdMobInterstitialHost(
            context = application,
            adUnitId = BuildConfig.ADMOB_INTERSTITIAL_AD_UNIT_ID,
        ),
        splashDelayMs = 900L,
        isDebugBuild = BuildConfig.DEBUG,
        remoteAdsConfigGateway = FirebaseRemoteAdsConfigGateway(application),
        adConsentGateway = UmpAdConsentManager(application, BuildConfig.DEBUG),
    )

    private val _uiState = MutableStateFlow(
        ParentUiState(
            isOnline = connectivityMonitor.isOnline.value,
            isFirebaseConfigured = authGateway.isFirebaseConfigured(),
            isUsingFirestore = dataSource.isFirestoreBacked,
            isDebugBuild = isDebugBuild,
        ),
    )
    val uiState: StateFlow<ParentUiState> = _uiState.asStateFlow()

    val feedbackController: FeedbackController = FeedbackController(scope = viewModelScope)

    private val signInMutex = Mutex()
    private var isBannerRouteVisible = false
    private var isAppInForeground = true
    private var persistedChildId: String? = null
    private var observationJob: Job? = null

    init {
        connectivityMonitor.start()

        val initialConsent = adConsentGateway?.consentState?.value?.canRequestAds
            ?: adsController.consentCanRequestAds.value
        adsController.setConsentCanRequestAds(initialConsent)

        if (adConsentGateway != null) {
            viewModelScope.launch {
                adConsentGateway.consentState.collect { consent ->
                    adsController.setConsentCanRequestAds(consent.canRequestAds)
                    _uiState.update {
                        it.copy(
                            canRequestAds = consent.canRequestAds,
                            isPrivacyOptionsRequired = consent.isPrivacyOptionsRequired,
                            debugConsentGeography = consent.debugGeography,
                        )
                    }
                    if (consent.canRequestAds && adsController.interstitialEnabled.value) {
                        interstitialHost?.ensureInitialized(canRequestAds = true)
                    }
                }
            }
        } else if (adsController.interstitialEnabled.value) {
            interstitialHost?.ensureInitialized(canRequestAds = adsController.consentCanRequestAds.value)
        }

        viewModelScope.launch {
            remoteAdsConfigGateway?.let { gateway ->
                val remoteConfig = runCatching { gateway.fetchAndActivate() }
                    .getOrDefault(com.example.parent.ads.AdsConfig())
                adsController.applyRemoteConfig(remoteConfig)
                if (adsController.interstitialEnabled.value) {
                    interstitialHost?.ensureInitialized(canRequestAds = adsController.consentCanRequestAds.value)
                }
            }
        }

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
            adsController.bannerEnabled.collect { enabled ->
                _uiState.update { it.copy(bannerAdsEnabled = enabled) }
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
                startObservingChildren(existingUser.uid)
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

    fun onAppForegroundChanged(inForeground: Boolean) {
        isAppInForeground = inForeground
        val isDataScreenVisible = _uiState.value.currentScreen == AppScreen.MAIN
        dataSource.setDataScreenActive(inForeground && isDataScreenVisible)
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
                        startObservingChildren(result.user.uid)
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
                        feedbackController.showInfo(localizedString(R.string.sign_in_cancelled))
                    }
                    SignInResult.NoAccount -> {
                        _uiState.update {
                            it.copy(
                                isSigningIn = false,
                                signInMessage = SignInMessageType.NO_ACCOUNT,
                            )
                        }
                        feedbackController.showError(localizedString(R.string.sign_in_failed_generic))
                    }
                    SignInResult.ConfigOrSha1 -> {
                        _uiState.update {
                            it.copy(
                                isSigningIn = false,
                                signInMessage = SignInMessageType.CONFIG_OR_SHA1,
                            )
                        }
                        feedbackController.showError(localizedString(R.string.sign_in_failed_generic))
                    }
                    is SignInResult.Unknown -> {
                        _uiState.update {
                            it.copy(
                                isSigningIn = false,
                                signInMessage = SignInMessageType.UNKNOWN,
                            )
                        }
                        feedbackController.showError(localizedString(R.string.sign_in_failed_generic))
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
        startObservingChildren(demoUser.uid)
    }

    fun signOut() {
        observationJob?.cancel()
        observationJob = null
        dataSource.setDataScreenActive(false)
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
                    requiresAppUpdate = false,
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
        val childSummary = currentChildren[index]
        val childId = childSummary.child.id
        persistedChildId = childId
        val months = computeMonthsForChild(childSummary)
        val activeMonth = if (_uiState.value.selectedAttendanceMonth in months) {
            _uiState.value.selectedAttendanceMonth
        } else {
            months.lastOrNull() ?: ParentUiState.AVAILABLE_MONTHS.last()
        }
        applyChildSelection(
            children = currentChildren,
            selectedIndex = index,
            availableMonths = months,
            monthKey = activeMonth,
        )
        viewModelScope.launch {
            preferences?.setSelectedChildId(childId)
            if (childSummary.monthlyAttendance.isEmpty()) {
                loadAttendanceFromSource(childId, activeMonth)
            }
        }
    }

    fun shiftAttendanceMonth(delta: Int) {
        val months = _uiState.value.availableAttendanceMonths
        val currentIdx = months.indexOf(_uiState.value.selectedAttendanceMonth)
        val nextIdx = (currentIdx + delta).coerceIn(0, (months.size - 1).coerceAtLeast(0))
        if (nextIdx == currentIdx || months.isEmpty()) return
        val nextMonth = months[nextIdx]
        _uiState.update { it.copy(selectedAttendanceMonth = nextMonth) }
        if (_uiState.value.demoDataMode == DemoDataMode.LOADING) {
            _uiState.update { it.copy(attendanceState = ScreenDataState.Loading) }
            return
        }
        val selected = _uiState.value.selectedChild ?: return
        val cachedMonth = selected.monthlyAttendance[nextMonth]
        if (cachedMonth != null) {
            _uiState.update {
                it.copy(
                    attendanceByMonth = cachedMonth,
                    attendanceState = if (cachedMonth.days.isEmpty()) {
                        ScreenDataState.Empty
                    } else {
                        ScreenDataState.Content(cachedMonth)
                    },
                )
            }
        } else {
            viewModelScope.launch {
                loadAttendanceFromSource(selected.child.id, nextMonth)
            }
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
        _uiState.update { it.copy(demoDataMode = mode) }
        (dataSource as? FakeParentDataSource)?.debugDataMode = mode
        if (mode == DemoDataMode.LOADING) {
            setAllSectionsLoading()
        }
    }

    fun refreshData() {
        val uid = _uiState.value.currentUser?.uid ?: return
        if (_uiState.value.demoDataMode == DemoDataMode.LOADING) {
            setAllSectionsLoading()
            _uiState.update { it.copy(isRefreshing = false) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            dataSource.retry(uid)
            _uiState.update { it.copy(isRefreshing = false) }
            if (_uiState.value.demoDataMode == DemoDataMode.ERROR || _uiState.value.childrenState is ScreenDataState.Error) {
                feedbackController.showError(localizedString(R.string.feedback_generic_error))
            } else {
                feedbackController.showSuccess(localizedString(R.string.feedback_refreshed))
            }
        }
    }

    fun retryLoad() {
        val uid = _uiState.value.currentUser?.uid ?: return
        if (_uiState.value.demoDataMode == DemoDataMode.LOADING) {
            setAllSectionsLoading()
            return
        }
        setAllSectionsLoading()
        dataSource.retry(uid)
    }

    fun requestAdConsentOnLaunch(activity: Activity) {
        val gateway = adConsentGateway ?: run {
            if (adsController.interstitialEnabled.value) {
                interstitialHost?.ensureInitialized(canRequestAds = adsController.consentCanRequestAds.value)
            }
            return
        }
        gateway.refreshConsentOnLaunch(activity) {
            if (adsController.interstitialEnabled.value && adsController.consentCanRequestAds.value) {
                interstitialHost?.ensureInitialized(canRequestAds = true)
            }
        }
    }

    fun showAdPrivacyOptions(activity: Activity?) {
        if (activity == null) return
        adConsentGateway?.showPrivacyOptionsForm(activity)
    }

    fun setDebugConsentGeography(mode: DebugConsentGeography, activity: Activity?) {
        if (!isDebugBuild) return
        adConsentGateway?.setDebugGeography(mode, activity)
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
            interstitialHost?.showIfReady(
                activity = activity,
                canRequestAds = adsController.consentCanRequestAds.value,
            )
        }
    }

    private fun startObservingChildren(uid: String) {
        observationJob?.cancel()
        dataSource.setDataScreenActive(isAppInForeground)
        observationJob = viewModelScope.launch {
            val savedId = persistedChildId ?: preferences?.selectedChildIdFlow?.firstOrNull()
            persistedChildId = savedId

            dataSource.observeChildren(uid).collect { loadState ->
                handleLoadState(loadState)
            }
        }
    }

    private fun handleLoadState(loadState: ParentChildrenLoadState) {
        when (loadState) {
            ParentChildrenLoadState.Loading -> {
                _uiState.update {
                    it.copy(
                        requiresAppUpdate = false,
                        dataErrorKind = DataErrorKind.GENERIC,
                    )
                }
                setAllSectionsLoading()
            }

            is ParentChildrenLoadState.Error -> {
                _uiState.update {
                    it.copy(
                        children = emptyList(),
                        requiresAppUpdate = false,
                        dataErrorKind = loadState.kind,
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
            }

            is ParentChildrenLoadState.Success -> {
                if (loadState.requiresAppUpdate) {
                    _uiState.update {
                        it.copy(
                            children = emptyList(),
                            requiresAppUpdate = true,
                            dataErrorKind = DataErrorKind.GENERIC,
                            attendanceByMonth = null,
                            fees = null,
                            results = emptyList(),
                            notices = emptyList(),
                            diaryEntries = emptyList(),
                        )
                    }
                    return
                }

                val list = loadState.children
                if (list.isEmpty()) {
                    _uiState.update {
                        it.copy(
                            children = emptyList(),
                            selectedChildIndex = 0,
                            requiresAppUpdate = false,
                            dataErrorKind = DataErrorKind.GENERIC,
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

                val matchedIdx = persistedChildId?.let { saved ->
                    list.indexOfFirst { it.child.id == saved }.takeIf { it >= 0 }
                }
                val selectedIdx = matchedIdx
                    ?: _uiState.value.selectedChildIndex.coerceIn(0, (list.size - 1).coerceAtLeast(0))
                val chosen = list[selectedIdx]
                val months = computeMonthsForChild(chosen)
                val targetMonth = if (_uiState.value.selectedAttendanceMonth in months) {
                    _uiState.value.selectedAttendanceMonth
                } else {
                    months.lastOrNull() ?: ParentUiState.AVAILABLE_MONTHS.last()
                }
                applyChildSelection(
                    children = list,
                    selectedIndex = selectedIdx,
                    availableMonths = months,
                    monthKey = targetMonth,
                )
            }
        }
    }

    private fun applyChildSelection(
        children: List<ChildSummary>,
        selectedIndex: Int,
        availableMonths: List<String>,
        monthKey: String,
    ) {
        val chosen = children[selectedIndex]
        val attendance = chosen.monthlyAttendance[monthKey] ?: chosen.attendanceSummary
        val fees = chosen.feesSummary
        val results = chosen.results
        val notices = chosen.latestNotices
        val diary = chosen.diaryEntries

        _uiState.update {
            it.copy(
                children = children,
                selectedChildIndex = selectedIndex,
                availableAttendanceMonths = availableMonths,
                selectedAttendanceMonth = monthKey,
                requiresAppUpdate = false,
                dataErrorKind = DataErrorKind.GENERIC,
                childrenState = ScreenDataState.Content(children),
                attendanceByMonth = attendance,
                attendanceState = if (attendance.days.isEmpty()) {
                    ScreenDataState.Empty
                } else {
                    ScreenDataState.Content(attendance)
                },
                fees = fees,
                feesState = if (fees.receipts.isEmpty() && fees.pendingAmountInr == 0 && fees.paidTotalInr == 0 && fees.dueItems.isEmpty()) {
                    ScreenDataState.Empty
                } else {
                    ScreenDataState.Content(fees)
                },
                results = results,
                resultsState = if (results.isEmpty()) {
                    ScreenDataState.Empty
                } else {
                    ScreenDataState.Content(results)
                },
                notices = notices,
                noticesState = if (notices.isEmpty()) {
                    ScreenDataState.Empty
                } else {
                    ScreenDataState.Content(notices)
                },
                diaryEntries = diary,
                diaryState = if (diary.isEmpty()) {
                    ScreenDataState.Empty
                } else {
                    ScreenDataState.Content(diary)
                },
            )
        }
    }

    private fun computeMonthsForChild(summary: ChildSummary): List<String> {
        val keys = summary.monthlyAttendance.keys.sorted()
        return if (keys.isNotEmpty()) keys else ParentUiState.AVAILABLE_MONTHS
    }

    private suspend fun loadAttendanceFromSource(childId: String, month: String) {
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

    private fun localizedString(@StringRes resId: Int): String {
        val app = getApplication<Application>()
        val locale = Locale.forLanguageTag(_uiState.value.language.code)
        val config = Configuration(app.resources.configuration).apply {
            setLocale(locale)
        }
        return app.createConfigurationContext(config).getString(resId)
    }

    override fun onCleared() {
        super.onCleared()
        observationJob?.cancel()
        feedbackController.clearAll()
        connectivityMonitor.stop()
        adsController.stopBannerRefreshLoop()
        (dataSource as? FirestoreParentDataSource)?.close()
    }
}
