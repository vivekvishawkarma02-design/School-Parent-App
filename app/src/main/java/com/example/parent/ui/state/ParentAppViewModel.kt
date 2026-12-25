package com.example.parent.ui.state

import android.app.Activity
import android.app.Application
import android.content.Context
import androidx.annotation.StringRes
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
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
import com.example.parent.data.FeatureFlagsGateway
import com.example.parent.data.FirebaseFeatureFlagsGateway
import com.example.parent.data.FirebaseParentLinkCodeClient
import com.example.parent.data.FirestoreParentDataSource
import com.example.parent.data.LinkChildOutcome
import com.example.parent.data.LinkCodeRateLimiter
import com.example.parent.data.LinkCodeValidator
import com.example.parent.data.ParentChildrenLoadState
import com.example.parent.data.ParentDataSource
import com.example.parent.data.ParentLinkCodeClient
import com.example.parent.data.ParentLinkCoordinator
import com.example.parent.data.ParentPreferences
import com.example.parent.data.PrepareLinkOutcome
import com.example.parent.data.PreparedLinkConfirmation
import com.example.parent.data.PreferencesRepository
import com.example.parent.data.SwitchableParentDataSource
import com.example.parent.data.UnlinkWriteResult
import com.example.parent.diagnostics.CrashCustomKey
import com.example.parent.diagnostics.CrashReporter
import com.example.parent.diagnostics.FirebaseCrashReporter
import com.example.parent.diagnostics.FirebaseLinkCheckGateway
import com.example.parent.diagnostics.LinkCheckRunner
import com.example.parent.model.AppLanguage
import com.example.parent.model.AppLockGraceDelay
import com.example.parent.model.ChildSummary
import com.example.parent.model.DebugDataSourceOverride
import com.example.parent.model.DemoDataMode
import com.example.parent.model.ThemeMode
import com.example.parent.network.AndroidConnectivityMonitor
import com.example.parent.network.ConnectivityMonitor
import com.example.parent.security.AndroidBiometricAuthenticator
import com.example.parent.security.AppLockStateMachine
import com.example.parent.security.BiometricAuthResult
import com.example.parent.security.BiometricAvailability
import com.example.parent.security.BiometricAuthenticator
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
    private val savedStateHandle: SavedStateHandle = SavedStateHandle(),
    private val biometricAuthenticator: BiometricAuthenticator? = null,
    private val appLockStateMachine: AppLockStateMachine = AppLockStateMachine(),
    private val crashReporter: CrashReporter? = null,
    private val featureFlagsGateway: FeatureFlagsGateway? = null,
    private val linkCodeClient: ParentLinkCodeClient? = null,
    private val nowProvider: () -> Long = System::currentTimeMillis,
    private val firestoreCacheWiper: (suspend () -> Unit)? = null,
    private val pendingWipeRetryAction: (suspend () -> Unit)? = null,
) : AndroidViewModel(application) {

    constructor(
        application: Application,
        savedStateHandle: SavedStateHandle,
    ) : this(
        application = application,
        dataSource = DataSourceProvider.createSwitchable(
            context = application,
            crashReporter = FirebaseCrashReporter(BuildConfig.DEBUG),
        ),
        authGateway = AuthManager(application),
        connectivityMonitor = AndroidConnectivityMonitor(application),
        preferences = PreferencesRepository(application),
        adsController = AdsController(initialConsentGranted = false),
        interstitialHost = AdMobInterstitialHost(
            context = application,
            adUnitId = AdsController.defaultInterstitialAdUnitId(),
        ),
        splashDelayMs = 900L,
        isDebugBuild = BuildConfig.DEBUG,
        remoteAdsConfigGateway = FirebaseRemoteAdsConfigGateway(application),
        adConsentGateway = UmpAdConsentManager(application, BuildConfig.DEBUG),
        savedStateHandle = savedStateHandle,
        biometricAuthenticator = AndroidBiometricAuthenticator(application),
        appLockStateMachine = AppLockStateMachine(),
        crashReporter = FirebaseCrashReporter(BuildConfig.DEBUG),
        featureFlagsGateway = FirebaseFeatureFlagsGateway(application),
        linkCodeClient = FirebaseParentLinkCodeClient(context = application),
    )

    constructor(application: Application) : this(application, SavedStateHandle())

    private val restoredTabFromSavedState: MainTab? = savedStateHandle
        .get<String>(KEY_LAST_TAB)
        ?.let { name -> MainTab.entries.firstOrNull { it.name == name } }

    private val _uiState = MutableStateFlow(
        ParentUiState(
            currentTab = restoredTabFromSavedState ?: MainTab.HOME,
            selectedAttendanceMonth = restoreSavedAttendanceMonth(savedStateHandle),
            isOnline = connectivityMonitor.isOnline.value,
            isFirebaseConfigured = authGateway.isFirebaseConfigured(),
            isUsingFirestore = dataSource.isFirestoreBacked,
            isDebugBuild = isDebugBuild,
            crashReportsEnabled = if (isDebugBuild) false else BuildConfig.CRASHLYTICS_ENABLED_BY_DEFAULT,
        ),
    )
    val uiState: StateFlow<ParentUiState> = _uiState.asStateFlow()

    val feedbackController: FeedbackController = FeedbackController(scope = viewModelScope)

    private val signInMutex = Mutex()
    private val linkMutex = Mutex()
    private var isBannerRouteVisible = false
    private var isAppInForeground = true
    private var persistedChildId: String? = savedStateHandle.get<String>(KEY_SELECTED_CHILD_ID)
    private var activeSessionUid: String? = null
    private var remoteUseFirestoreFlag: Boolean = BuildConfig.USE_FIRESTORE_DATA_SOURCE
    private var debugOverride: DebugDataSourceOverride = DebugDataSourceOverride.AUTO
    private var observationJob: Job? = null

    private val linkCoordinator: ParentLinkCoordinator? by lazy {
        linkCodeClient?.let { client ->
            ParentLinkCoordinator(
                client = client,
                readMeter = (dataSource as? FirestoreParentDataSource)?.readMeter
                    ?: (dataSource as? SwitchableParentDataSource)?.firestoreDataSource?.readMeter,
                crashReporter = crashReporter,
                nowProvider = nowProvider,
            )
        }
    }

    private val accountDeletionCoordinator: com.example.parent.data.AccountDeletionCoordinator by lazy {
        com.example.parent.data.AccountDeletionCoordinator(
            authGateway = authGateway,
            preferences = preferences,
            clearUnreadStore = { com.example.parent.data.NoticeUnreadStore(getApplication<Application>()).clearAll() },
            clearSelectedChildPath = { dataSource.setSelectedChildPath(null) },
            unlinkChild = { path, uid ->
                linkCoordinator?.removeMyAccess(path, uid, _uiState.value.isOnline) ?: UnlinkWriteResult.Success
            },
            crashReporter = crashReporter,
            clearDiagnostics = { com.example.parent.diagnostics.LocalStateWiper.clearDiagnosticsAndCaches() },
            wipeFirestoreCache = { invokeFirestoreWipe() },
        )
    }

    init {
        connectivityMonitor.start()

        crashReporter?.setCustomKey(
            CrashCustomKey.APP_VERSION,
            "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
        )
        crashReporter?.setCustomKey(
            CrashCustomKey.DATA_SOURCE_TYPE,
            if (dataSource.isFirestoreBacked) "FIRESTORE" else "FAKE",
        )
        crashReporter?.setCustomKey(CrashCustomKey.SCREEN, AppScreen.SPLASH.name)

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
                    .onFailure { err ->
                        crashReporter?.recordNonFatal(err, "remote_ads_config")
                    }
                    .getOrDefault(com.example.parent.ads.AdsConfig())
                adsController.applyRemoteConfig(remoteConfig)
                if (adsController.interstitialEnabled.value) {
                    interstitialHost?.ensureInitialized(canRequestAds = adsController.consentCanRequestAds.value)
                }
            }
        }

        viewModelScope.launch {
            featureFlagsGateway?.let { flags ->
                val snapshot = applyRemoteFeatureFlags(
                    context = getApplication(),
                    gateway = flags,
                    isDebugBuild = isDebugBuild,
                    crashReporter = crashReporter,
                )
                remoteUseFirestoreFlag = snapshot.useFirestore
                _uiState.update { it.copy(legalSupportConfig = snapshot.toLegalSupportConfig()) }
                reconcileDataSource()
            }
        }

        viewModelScope.launch {
            accountDeletionCoordinator.state.collect { deletion ->
                _uiState.update { it.copy(accountDeletion = deletion) }
            }
        }

        viewModelScope.launch {
            connectivityMonitor.isOnline.collect { online ->
                _uiState.update { it.copy(isOnline = online) }
            }
        }

        viewModelScope.launch {
            appLockStateMachine.state.collect { lockState ->
                _uiState.update { it.copy(appLock = lockState) }
                crashReporter?.setCustomKey(
                    CrashCustomKey.LOCK_ENABLED,
                    lockState.isEnabled.toString(),
                )
            }
        }

        preferences?.let { prefs ->
            viewModelScope.launch {
                prefs.languageFlow.collect { lang ->
                    _uiState.update { it.copy(language = lang) }
                    crashReporter?.setCustomKey(CrashCustomKey.LANGUAGE, lang.code)
                }
            }

            viewModelScope.launch {
                prefs.themeModeFlow.collect { theme ->
                    _uiState.update { it.copy(themeMode = theme) }
                    crashReporter?.setCustomKey(CrashCustomKey.THEME, theme.name)
                }
            }

            viewModelScope.launch {
                prefs.selectedChildIdFlow.collect { savedId ->
                    if (!savedId.isNullOrBlank()) {
                        persistedChildId = savedId
                        savedStateHandle[KEY_SELECTED_CHILD_ID] = savedId
                    }
                }
            }

            viewModelScope.launch {
                prefs.debugDataSourceOverrideFlow.collect { override ->
                    if (isDebugBuild) {
                        debugOverride = override
                        reconcileDataSource()
                    }
                }
            }

            viewModelScope.launch {
                prefs.linkWrongAttemptsFlow.collect { attempts ->
                    _uiState.update { it.copy(linkWrongAttempts = attempts) }
                }
            }

            viewModelScope.launch {
                prefs.linkCooldownUntilMsFlow.collect { cooldownUntil ->
                    val remaining = LinkCodeRateLimiter.remainingMinutesCeil(nowProvider(), cooldownUntil)
                    _uiState.update {
                        it.copy(
                            linkCooldownUntilMs = cooldownUntil,
                            linkCooldownRemainingMinutes = remaining,
                        )
                    }
                }
            }

            viewModelScope.launch {
                prefs.crashReportsEnabledFlow.collect { enabled ->
                    crashReporter?.setCollectionEnabled(enabled)
                    _uiState.update { it.copy(crashReportsEnabled = enabled) }
                }
            }

            viewModelScope.launch {
                prefs.appLockEnabledFlow.collect { enabled ->
                    val authenticated = _uiState.value.currentUser != null
                    appLockStateMachine.syncPreferences(
                        enabled = enabled,
                        graceDelay = appLockStateMachine.state.value.graceDelay,
                        isAuthenticatedSession = authenticated,
                    )
                }
            }

            viewModelScope.launch {
                prefs.appLockGraceDelayFlow.collect { graceDelay ->
                    val authenticated = _uiState.value.currentUser != null
                    appLockStateMachine.syncPreferences(
                        enabled = appLockStateMachine.state.value.isEnabled,
                        graceDelay = graceDelay,
                        isAuthenticatedSession = authenticated,
                    )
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
            isBannerVisible = { isBannerRouteVisible && !_uiState.value.appLock.isLocked },
            isOnline = { _uiState.value.isOnline },
        )

        viewModelScope.launch {
            if (splashDelayMs > 0L) {
                delay(splashDelayMs)
            }
            val initialLockEnabled = preferences?.appLockEnabledFlow?.firstOrNull() ?: false
            val initialGraceDelay = preferences?.appLockGraceDelayFlow?.firstOrNull()
                ?: AppLockGraceDelay.SECONDS_30
            val savedTabFromPrefs = preferences?.lastTabKeyFlow?.firstOrNull()
                ?.let { name -> MainTab.entries.firstOrNull { it.name == name } }
            val savedChildFromPrefs = preferences?.selectedChildIdFlow?.firstOrNull()
            if (persistedChildId == null && !savedChildFromPrefs.isNullOrBlank()) {
                persistedChildId = savedChildFromPrefs
                savedStateHandle[KEY_SELECTED_CHILD_ID] = savedChildFromPrefs
            }
            val targetTab = restoredTabFromSavedState ?: savedTabFromPrefs ?: MainTab.HOME
            savedStateHandle[KEY_LAST_TAB] = targetTab.name

            val existingUser = authGateway.currentSignedInUser()
            val hasSession = existingUser != null
            appLockStateMachine.syncPreferences(
                enabled = initialLockEnabled,
                graceDelay = initialGraceDelay,
                isAuthenticatedSession = hasSession,
            )
            appLockStateMachine.onSessionReady(
                isAuthenticatedSession = hasSession,
                justCompletedInteractiveSignIn = false,
            )
            val lockAfterReady = appLockStateMachine.state.value

            if (existingUser != null) {
                activeSessionUid = existingUser.uid
                _uiState.update {
                    it.copy(
                        currentUser = existingUser,
                        currentScreen = AppScreen.MAIN,
                        currentTab = targetTab,
                        signInMessage = null,
                        appLock = lockAfterReady,
                    )
                }
                reconcileDataSource()
                if (!lockAfterReady.isLocked) {
                    (pendingWipeRetryAction ?: { com.example.parent.data.ParentFirestoreProvider.retryPendingWipeIfNeeded(getApplication()) }).invoke()
                    startObservingChildren(existingUser.uid)
                } else {
                    dataSource.setSelectedChildPath(null)
                    dataSource.setDataScreenActive(false)
                }
            } else {
                _uiState.update {
                    it.copy(
                        currentScreen = AppScreen.SIGN_IN,
                        currentTab = targetTab,
                        appLock = lockAfterReady,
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
        val state = _uiState.value
        val hasSession = state.currentScreen == AppScreen.MAIN && state.currentUser != null
        if (inForeground) {
            appLockStateMachine.onForegrounded(hasSession)
        } else {
            appLockStateMachine.onBackgrounded(hasSession)
        }
        val lockState = appLockStateMachine.state.value
        _uiState.update { it.copy(appLock = lockState) }
        val isDataScreenVisible = state.currentScreen == AppScreen.MAIN && !lockState.isLocked
        if (!inForeground || lockState.isLocked) {
            if (lockState.isLocked) {
                dataSource.setSelectedChildPath(null)
            }
            dataSource.setDataScreenActive(false)
        } else {
            val activePath = _uiState.value.selectedChild?.child?.documentPath?.takeIf { it.isNotBlank() }
            dataSource.setSelectedChildPath(activePath)
            dataSource.setDataScreenActive(isDataScreenVisible)
        }
    }

    fun currentTimeMs(): Long = nowProvider()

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
                        if (activeSessionUid != null && activeSessionUid != result.user.uid) {
                            persistedChildId = null
                            savedStateHandle.remove<String>(KEY_SELECTED_CHILD_ID)
                            preferences?.clearSelectedChildId()
                            preferences?.clearAllPreferences()
                            dataSource.clearSession()
                            com.example.parent.diagnostics.LocalStateWiper.clearAllSessionStores(getApplication<Application>())
                            invokeFirestoreWipe()
                        }
                        activeSessionUid = result.user.uid
                        appLockStateMachine.onSessionReady(
                            isAuthenticatedSession = true,
                            justCompletedInteractiveSignIn = true,
                        )
                        val tabToOpen = _uiState.value.currentTab
                        savedStateHandle[KEY_LAST_TAB] = tabToOpen.name
                        _uiState.update {
                            it.copy(
                                isSigningIn = false,
                                currentUser = result.user,
                                currentScreen = AppScreen.MAIN,
                                currentTab = tabToOpen,
                                signInMessage = null,
                                isFirstLoadPending = it.demoDataMode == DemoDataMode.NORMAL,
                                appLock = appLockStateMachine.state.value,
                                pendingLinkConfirmation = null,
                                selfUnlinkSupported = true,
                            )
                        }
                        reconcileDataSource()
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
            displayName = localizedString(R.string.demo_parent_name),
            email = "demo.parent@example.com",
            isDemoMode = true,
        )
        if (activeSessionUid != null && activeSessionUid != demoUser.uid) {
            persistedChildId = null
            savedStateHandle.remove<String>(KEY_SELECTED_CHILD_ID)
            viewModelScope.launch { preferences?.clearAllPreferences() }
            dataSource.clearSession()
            com.example.parent.diagnostics.LocalStateWiper.clearAllSessionStores(getApplication<Application>())
        }
        activeSessionUid = demoUser.uid
        appLockStateMachine.onSessionReady(
            isAuthenticatedSession = true,
            justCompletedInteractiveSignIn = true,
        )
        _uiState.update {
            it.copy(
                currentUser = demoUser,
                currentScreen = AppScreen.MAIN,
                currentTab = MainTab.HOME,
                signInMessage = null,
                appLock = appLockStateMachine.state.value,
            )
        }
        reconcileDataSource()
        startObservingChildren(demoUser.uid)
    }

    fun signOut() {
        resetLocalSessionState()
        viewModelScope.launch {
            executeSignOutSequence(
                preferences = preferences,
                authGateway = authGateway,
                wipeFirestoreCache = { invokeFirestoreWipe() },
                onFinalize = ::finalizeSignedOutState,
            )
        }
    }

    private suspend fun invokeFirestoreWipe() {
        firestoreCacheWiper?.invoke() ?: com.example.parent.data.ParentFirestoreProvider.wipeOfflineCacheAndReset(
            context = getApplication(),
            onlyIfActiveOrPending = true,
        )
    }

    fun deleteAccount(activityContext: Context?) {
        val snapshot = _uiState.value
        if (snapshot.accountDeletion.isBusy) return
        viewModelScope.launch {
            val result = accountDeletionCoordinator.deleteAccount(
                uid = snapshot.currentUser?.uid,
                isDemoSession = snapshot.isDemoSession,
                isOnline = snapshot.isOnline,
                children = snapshot.children,
                activityContext = activityContext,
            )
            if (result.phase == com.example.parent.data.AccountDeletionPhase.SUCCESS) {
                resetLocalSessionState()
            }
        }
    }

    fun resetAccountDeletion() = accountDeletionCoordinator.reset()

    fun completeAccountDeletion() {
        accountDeletionCoordinator.reset()
        resetLocalSessionState()
        finalizeSignedOutState()
    }

    private fun resetLocalSessionState() {
        observationJob?.cancel()
        observationJob = null
        activeSessionUid = null
        persistedChildId = null
        dataSource.setSelectedChildPath(null)
        dataSource.setDataScreenActive(false)
        dataSource.clearSession()
        appLockStateMachine.onSignedOut()
        savedStateHandle.remove<String>(KEY_SELECTED_CHILD_ID)
        savedStateHandle.remove<String>(KEY_LAST_TAB)
        savedStateHandle.remove<String>(KEY_SELECTED_ATTENDANCE_MONTH)
        com.example.parent.diagnostics.LocalStateWiper.clearAllSessionStores(getApplication())
    }

    private fun finalizeSignedOutState() {
        ((dataSource as? SwitchableParentDataSource)?.fakeDataSource ?: (dataSource as? FakeParentDataSource))
            ?.debugDataMode = DemoDataMode.NORMAL
        _uiState.update { it.withSignedOutReset(it.isFirebaseConfigured) }
        reconcileDataSource()
    }

    fun selectTab(tab: MainTab) {
        savedStateHandle[KEY_LAST_TAB] = tab.name
        _uiState.update { it.copy(currentTab = tab) }
        updateCrashScreenName(tab.name)
        viewModelScope.launch {
            preferences?.setLastTabKey(tab.name)
        }
    }

    fun selectChild(index: Int) {
        val currentChildren = _uiState.value.children
        if (index !in currentChildren.indices) return
        val childSummary = currentChildren[index]
        val childId = childSummary.child.id
        persistedChildId = childId
        savedStateHandle[KEY_SELECTED_CHILD_ID] = childId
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
                feedbackController.withLoading(
                    message = localizedString(R.string.loading_switching_child),
                ) {
                    loadAttendanceFromSource(childId, activeMonth)
                }
            }
        }
    }

    fun shiftAttendanceMonth(delta: Int) {
        val months = _uiState.value.availableAttendanceMonths
        val currentIdx = months.indexOf(_uiState.value.selectedAttendanceMonth)
        val nextIdx = (currentIdx + delta).coerceIn(0, (months.size - 1).coerceAtLeast(0))
        if (nextIdx == currentIdx || months.isEmpty()) return
        val nextMonth = months[nextIdx]
        savedStateHandle[KEY_SELECTED_ATTENDANCE_MONTH] = nextMonth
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
                    attendanceState = if (cachedMonth.days.isEmpty() && !cachedMonth.has30DaySummary) {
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
        ((dataSource as? SwitchableParentDataSource)?.fakeDataSource ?: (dataSource as? FakeParentDataSource))
            ?.debugDataMode = mode
        if (mode == DemoDataMode.LOADING) {
            setAllSectionsLoading()
        }
    }

    fun setDebugDataSourceOverride(override: DebugDataSourceOverride) {
        if (!isDebugBuild) return
        debugOverride = override
        _uiState.update { it.copy(debugDataSourceOverride = override) }
        viewModelScope.launch {
            preferences?.setDebugDataSourceOverride(override)
        }
        reconcileDataSource()
    }

    fun refreshData() {
        val uid = _uiState.value.currentUser?.uid ?: return
        if (!_uiState.value.isOnline) {
            _uiState.update { it.copy(isRefreshing = false) }
            feedbackController.showError(localizedString(R.string.link_child_error_offline))
            return
        }
        if (_uiState.value.demoDataMode == DemoDataMode.LOADING) {
            setAllSectionsLoading()
            _uiState.update { it.copy(isRefreshing = false) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            val refreshedOk = try {
                feedbackController.withLoading(
                    message = localizedString(R.string.loading_refreshing_data),
                ) {
                    dataSource.refreshNow(uid)
                }
            } finally {
                _uiState.update { it.copy(isRefreshing = false) }
            }
            if (!refreshedOk || _uiState.value.demoDataMode == DemoDataMode.ERROR || _uiState.value.childrenState is ScreenDataState.Error) {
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

    fun openAddChildDialog() {
        val cooldownMinutes = LinkCodeRateLimiter.remainingMinutesCeil(
            nowMs = nowProvider(),
            cooldownUntilMs = _uiState.value.linkCooldownUntilMs,
        )
        _uiState.update {
            it.copy(
                showAddChildDialog = true,
                linkCodeError = null,
                linkCooldownRemainingMinutes = cooldownMinutes,
            )
        }
    }

    fun dismissAddChildDialog() {
        _uiState.update {
            it.copy(
                showAddChildDialog = false,
                linkCodeError = null,
                linkCodeInput = "",
                pendingLinkConfirmation = null,
            )
        }
    }

    fun onLinkCodeInputChange(raw: String) {
        val normalized = LinkCodeValidator.normalizeInput(raw)
        val cooldownMinutes = LinkCodeRateLimiter.remainingMinutesCeil(
            nowMs = nowProvider(),
            cooldownUntilMs = _uiState.value.linkCooldownUntilMs,
        )
        _uiState.update {
            it.copy(
                linkCodeInput = normalized,
                linkCodeError = null,
                pendingLinkConfirmation = null,
                linkCooldownRemainingMinutes = cooldownMinutes,
            )
        }
    }

    fun submitLinkChildCode() {
        val coordinator = linkCoordinator
        val uid = _uiState.value.currentUser?.uid.orEmpty()
        if (coordinator == null || uid.isBlank()) {
            _uiState.update { it.copy(linkCodeError = localizedString(R.string.link_child_error_permission)) }
            return
        }
        if (_uiState.value.isLinkingChild || !linkMutex.tryLock()) return

        viewModelScope.launch {
            try {
                _uiState.update {
                    it.copy(
                        isLinkingChild = true,
                        linkCodeError = null,
                        pendingLinkConfirmation = null,
                    )
                }
                val alreadyLinkedKeys = _uiState.value.children.map { it.child.id }.toSet()
                val outcome = coordinator.prepareLinkConfirmation(
                    rawToken = _uiState.value.linkCodeInput,
                    guardianUid = uid,
                    isOnline = _uiState.value.isOnline,
                    alreadyLinkedChildKeys = alreadyLinkedKeys,
                    currentAttempts = _uiState.value.linkWrongAttempts,
                    cooldownUntilMs = _uiState.value.linkCooldownUntilMs,
                    onRateLimitStateChanged = { nextAttempts, nextCooldown ->
                        preferences?.setLinkWrongAttempts(nextAttempts)
                        preferences?.setLinkCooldownUntilMs(nextCooldown)
                        val remaining = LinkCodeRateLimiter.remainingMinutesCeil(nowProvider(), nextCooldown)
                        _uiState.update {
                            it.copy(
                                linkWrongAttempts = nextAttempts,
                                linkCooldownUntilMs = nextCooldown,
                                linkCooldownRemainingMinutes = remaining,
                            )
                        }
                    },
                )
                when (outcome) {
                    is PrepareLinkOutcome.ReadyToConfirm -> {
                        _uiState.update {
                            it.copy(
                                isLinkingChild = false,
                                linkCodeError = null,
                                pendingLinkConfirmation = outcome.prepared,
                            )
                        }
                    }
                    is PrepareLinkOutcome.RateLimited -> {
                        _uiState.update { it.copy(linkCooldownRemainingMinutes = outcome.remainingMinutes) }
                        setLinkError(localizedFormattedString(R.string.link_child_error_rate_limited, outcome.remainingMinutes))
                    }
                    PrepareLinkOutcome.AlreadyLinked -> {
                        val msg = localizedString(prepareOutcomeErrorRes(outcome))
                        feedbackController.showInfo(msg)
                        setLinkError(msg)
                    }
                    else -> setLinkError(localizedString(prepareOutcomeErrorRes(outcome)))
                }
            } finally {
                if (linkMutex.isLocked) {
                    linkMutex.unlock()
                }
            }
        }
    }

    fun confirmPendingLink() {
        val prepared: PreparedLinkConfirmation = _uiState.value.pendingLinkConfirmation ?: return
        val coordinator = linkCoordinator ?: return
        val uid = _uiState.value.currentUser?.uid.orEmpty()
        if (uid.isBlank() || _uiState.value.isLinkingChild || !linkMutex.tryLock()) return

        viewModelScope.launch {
            try {
                _uiState.update {
                    it.copy(
                        isLinkingChild = true,
                        linkCodeError = null,
                        pendingLinkConfirmation = null,
                    )
                }
                val outcome = coordinator.confirmAndRedeemLink(
                    prepared = prepared,
                    guardianUid = uid,
                    isOnline = _uiState.value.isOnline,
                    onResetRateLimit = {
                        preferences?.setLinkWrongAttempts(0)
                        preferences?.setLinkCooldownUntilMs(0L)
                    },
                )
                when (outcome) {
                    is LinkChildOutcome.Success -> {
                        val linkedId = outcome.linkedSummary?.child?.id ?: prepared.childKey
                        persistedChildId = linkedId
                        savedStateHandle[KEY_SELECTED_CHILD_ID] = linkedId
                        preferences?.setSelectedChildId(linkedId)
                        _uiState.update {
                            it.copy(
                                isLinkingChild = false,
                                showAddChildDialog = false,
                                linkCodeInput = "",
                                linkCodeError = null,
                                pendingLinkConfirmation = null,
                                linkWrongAttempts = 0,
                                linkCooldownUntilMs = 0L,
                                linkCooldownRemainingMinutes = 0,
                            )
                        }
                        dataSource.refreshNow(uid)
                        selectTab(MainTab.HOME)
                        feedbackController.showSuccess(localizedString(R.string.link_child_success_banner))
                    }
                    LinkChildOutcome.TooManyGuardians,
                    LinkChildOutcome.BatchPermissionDenied,
                    LinkChildOutcome.Offline,
                    LinkChildOutcome.PermissionDenied,
                    LinkChildOutcome.GenericError,
                    -> setLinkError(localizedString(redeemOutcomeErrorRes(outcome)))
                }
            } finally {
                if (linkMutex.isLocked) {
                    linkMutex.unlock()
                }
            }
        }
    }

    fun dismissPendingLinkConfirmation() {
        _uiState.update { it.copy(pendingLinkConfirmation = null) }
    }

    private fun setLinkError(message: String) {
        _uiState.update {
            it.copy(
                isLinkingChild = false,
                pendingLinkConfirmation = null,
                linkCodeError = message,
            )
        }
    }

    fun removeChildAccess(summary: ChildSummary) {
        val coordinator = linkCoordinator ?: return
        val uid = _uiState.value.currentUser?.uid ?: return
        viewModelScope.launch {
            val result = feedbackController.withLoading(
                message = localizedString(R.string.loading_refreshing_data),
            ) {
                coordinator.removeMyAccess(
                    documentPath = summary.child.documentPath,
                    guardianUid = uid,
                    isOnline = _uiState.value.isOnline,
                )
            }
            when (result) {
                UnlinkWriteResult.Success -> {
                    if (persistedChildId == summary.child.id) {
                        persistedChildId = null
                        savedStateHandle.remove<String>(KEY_SELECTED_CHILD_ID)
                        preferences?.clearSelectedChildId()
                    }
                    preferences?.clearHomeworkTokensForChild(summary.child.id)
                    com.example.parent.data.NoticeUnreadStore(getApplication<Application>()).clearChild(uid, summary.child.id)
                    val unlinkedBusKey = summary.child.transport?.busKey.orEmpty().trim()
                    val unlinkedOrgId = summary.child.orgId.trim()
                    val stillUsedBySibling = unlinkedBusKey.isNotEmpty() && _uiState.value.children.any {
                        it.child.id != summary.child.id &&
                            it.child.orgId.trim() == unlinkedOrgId &&
                            it.child.transport?.busKey.orEmpty().trim() == unlinkedBusKey
                    }
                    if (unlinkedOrgId.isNotEmpty() && unlinkedBusKey.isNotEmpty() && !stillUsedBySibling) {
                        preferences?.clearCachedBusRoute(unlinkedOrgId, unlinkedBusKey)
                    }
                    dataSource.refreshNow(uid)
                    feedbackController.showSuccess(localizedString(R.string.remove_child_success_banner))
                }
                UnlinkWriteResult.PermissionDenied -> {
                    _uiState.update { it.copy(selfUnlinkSupported = false) }
                    feedbackController.showError(localizedString(R.string.remove_child_denied_banner))
                }
                UnlinkWriteResult.Offline -> {
                    feedbackController.showError(localizedString(R.string.link_child_error_offline))
                }
                UnlinkWriteResult.Error -> {
                    feedbackController.showError(localizedString(R.string.feedback_generic_error))
                }
            }
        }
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

    fun requestToggleAppLock(activity: FragmentActivity?, enable: Boolean) {
        if (!enable) {
            appLockStateMachine.onLockDisabled()
            _uiState.update {
                it.copy(
                    appLock = appLockStateMachine.state.value,
                    appLockEnrollmentHelpVisible = false,
                )
            }
            crashReporter?.setCustomKey(CrashCustomKey.LOCK_ENABLED, "false")
            viewModelScope.launch {
                preferences?.setAppLockEnabled(false)
            }
            return
        }

        val authenticator = biometricAuthenticator
        val availability = authenticator?.checkAvailability() ?: BiometricAvailability.UNAVAILABLE
        if (authenticator == null || availability != BiometricAvailability.AVAILABLE || activity == null) {
            appLockStateMachine.onLockDisabled()
            _uiState.update {
                it.copy(
                    appLock = appLockStateMachine.state.value,
                    appLockEnrollmentHelpVisible = true,
                )
            }
            feedbackController.showInfo(localizedString(R.string.app_lock_no_credential_message))
            viewModelScope.launch {
                preferences?.setAppLockEnabled(false)
            }
            return
        }

        _uiState.update { it.copy(appLockEnrollmentHelpVisible = false) }
        appLockStateMachine.markPromptStarted()
        _uiState.update { it.copy(appLock = appLockStateMachine.state.value) }

        authenticator.authenticate(
            activity = activity,
            title = localizedString(R.string.app_lock_enable_prompt_title),
            subtitle = localizedString(R.string.app_lock_enable_prompt_subtitle),
            allowDeviceCredentialOnly = false,
        ) { result ->
            appLockStateMachine.onAuthenticationResult(result, wasEnableFlow = true)
            val updatedLock = appLockStateMachine.state.value
            when (result) {
                BiometricAuthResult.Success -> {
                    _uiState.update {
                        it.copy(
                            appLock = updatedLock,
                            appLockEnrollmentHelpVisible = false,
                        )
                    }
                    crashReporter?.setCustomKey(CrashCustomKey.LOCK_ENABLED, "true")
                    viewModelScope.launch {
                        preferences?.setAppLockEnabled(true)
                    }
                }
                BiometricAuthResult.NoCredentialEnrolled -> {
                    _uiState.update {
                        it.copy(
                            appLock = updatedLock,
                            appLockEnrollmentHelpVisible = true,
                        )
                    }
                    feedbackController.showInfo(localizedString(R.string.app_lock_no_credential_message))
                    viewModelScope.launch {
                        preferences?.setAppLockEnabled(false)
                    }
                }
                BiometricAuthResult.Cancelled,
                is BiometricAuthResult.Lockout,
                is BiometricAuthResult.HardwareError,
                -> {
                    _uiState.update { it.copy(appLock = updatedLock) }
                    feedbackController.showInfo(localizedString(R.string.app_lock_enable_cancelled))
                    viewModelScope.launch {
                        preferences?.setAppLockEnabled(false)
                    }
                }
            }
        }
    }

    fun setAppLockGraceDelay(delay: AppLockGraceDelay) {
        appLockStateMachine.syncPreferences(
            enabled = _uiState.value.appLock.isEnabled,
            graceDelay = delay,
            isAuthenticatedSession = _uiState.value.currentUser != null,
        )
        _uiState.update { it.copy(appLock = appLockStateMachine.state.value) }
        viewModelScope.launch {
            preferences?.setAppLockGraceDelay(delay)
        }
    }

    fun autoPromptAppLockIfNeeded(activity: FragmentActivity?) {
        if (activity == null) return
        if (appLockStateMachine.consumeAutoPromptIfNeeded()) {
            unlockApp(activity = activity, allowDeviceCredentialOnly = false)
        }
    }

    fun unlockApp(activity: FragmentActivity?, allowDeviceCredentialOnly: Boolean = false) {
        if (activity == null) return
        val lock = _uiState.value.appLock
        if (!lock.isLocked || lock.isPrompting) return
        val authenticator = biometricAuthenticator ?: return

        appLockStateMachine.markPromptStarted()
        _uiState.update { it.copy(appLock = appLockStateMachine.state.value) }

        authenticator.authenticate(
            activity = activity,
            title = localizedString(R.string.app_lock_prompt_title),
            subtitle = localizedString(R.string.app_lock_prompt_subtitle),
            allowDeviceCredentialOnly = allowDeviceCredentialOnly,
        ) { result ->
            appLockStateMachine.onAuthenticationResult(result, wasEnableFlow = false)
            val nextLock = appLockStateMachine.state.value
            _uiState.update { it.copy(appLock = nextLock) }
            if (result == BiometricAuthResult.Success) {
                val uid = _uiState.value.currentUser?.uid
                val activePath = _uiState.value.selectedChild?.child?.documentPath?.takeIf { it.isNotBlank() }
                dataSource.setSelectedChildPath(activePath)
                if (uid != null && observationJob == null) {
                    startObservingChildren(uid)
                }
                dataSource.setDataScreenActive(
                    isAppInForeground && _uiState.value.currentScreen == AppScreen.MAIN,
                )
            }
        }
    }

    fun setCrashReportsEnabled(enabled: Boolean) {
        crashReporter?.setCollectionEnabled(enabled)
        _uiState.update { it.copy(crashReportsEnabled = enabled) }
        viewModelScope.launch {
            preferences?.setCrashReportsEnabled(enabled)
        }
        if (!enabled) {
            feedbackController.showInfo(localizedString(R.string.crash_reports_disabled_toast))
        }
    }

    fun triggerDebugTestCrash() {
        if (!isDebugBuild) return
        if (crashReporter != null) {
            crashReporter.triggerDebugTestCrash(isDebugBuild)
        } else {
            throw RuntimeException("Debug test crash triggered from Developer Options")
        }
    }

    fun updateCrashScreenName(screenName: String) {
        crashReporter?.setCustomKey(CrashCustomKey.SCREEN, screenName)
    }

    fun notifyTaskCompletedForInterstitial(activity: Activity?) {
        val state = _uiState.value
        val isSignIn = state.currentScreen != AppScreen.MAIN || state.isSigningIn || state.appLock.isLocked
        val isTaskInProgress = state.showAddChildDialog || state.pendingLinkConfirmation != null || state.isLinkingChild
        adsController.onTaskCompleted(
            isSignInFlow = isSignIn,
            isOfflineDialogVisible = !state.isOnline,
            isTaskInProgress = isTaskInProgress,
        ) {
            interstitialHost?.showIfReady(
                activity = activity,
                canRequestAds = adsController.consentCanRequestAds.value,
            )
        }
    }

    private fun reconcileDataSource() {
        val user = _uiState.value.currentUser
        val targetUseFirestore = resolveTargetUseFirestore(
            dataSource = dataSource,
            isDemoUser = user?.isDemoMode == true,
            isDebugBuild = isDebugBuild,
            remoteUseFirestoreFlag = remoteUseFirestoreFlag,
            debugOverride = debugOverride,
        )
        (dataSource as? SwitchableParentDataSource)?.setUseFirestore(targetUseFirestore)
        _uiState.update {
            it.copy(
                isUsingFirestore = targetUseFirestore,
                debugDataSourceOverride = debugOverride,
            )
        }
        crashReporter?.setCustomKey(
            CrashCustomKey.DATA_SOURCE_TYPE,
            if (targetUseFirestore) "FIRESTORE" else "FAKE",
        )
        if (user != null && _uiState.value.currentScreen == AppScreen.MAIN && !_uiState.value.appLock.isLocked) {
            val activePath = _uiState.value.selectedChild?.child?.documentPath?.takeIf { it.isNotBlank() }
            dataSource.setSelectedChildPath(activePath)
            dataSource.setDataScreenActive(isAppInForeground)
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
                        isFromCache = false,
                        dataErrorKind = DataErrorKind.GENERIC,
                    )
                }
                setAllSectionsLoading()
            }

            is ParentChildrenLoadState.Error -> {
                dataSource.setSelectedChildPath(null)
                _uiState.update { it.recordLoadErrorAndMapState(loadState.kind, persistedChildId) }
            }

            is ParentChildrenLoadState.Success -> {
                val list = loadState.children
                val hadLinkedBefore = _uiState.value.hasLinkedChildHistory(persistedChildId)
                _uiState.value.recordFreshServerSyncIfEligible(list.isNotEmpty(), loadState.isFromCache, nowProvider())
                if (loadState.removedChildCount > 0) {
                    if (persistedChildId != null && list.none { it.child.id == persistedChildId }) {
                        persistedChildId = null
                        savedStateHandle.remove<String>(KEY_SELECTED_CHILD_ID)
                        viewModelScope.launch { preferences?.clearSelectedChildId() }
                    }
                    feedbackController.showInfo(localizedString(R.string.child_removed_external_banner))
                }
                if (loadState.requiresAppUpdate) {
                    dataSource.setSelectedChildPath(null)
                    _uiState.update { it.withRequiresUpdateState(loadState.isFromCache) }
                    return
                }
                if (list.isEmpty()) {
                    val isUnlinked = loadState.removedChildCount > 0 || (!loadState.isFromCache && hadLinkedBefore)
                    dataSource.setSelectedChildPath(null)
                    _uiState.update { it.withEmptyChildrenState(loadState.isFromCache, isUnlinked) }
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
                    isFromCache = loadState.isFromCache,
                )
            }
        }
    }

    private fun applyChildSelection(
        children: List<ChildSummary>,
        selectedIndex: Int,
        availableMonths: List<String>,
        monthKey: String,
        isFromCache: Boolean = _uiState.value.isFromCache,
    ) {
        val chosen = children[selectedIndex]
        dataSource.setSelectedChildPath(chosen.child.documentPath.takeIf { it.isNotBlank() })
        _uiState.update {
            it.withAppliedChildSelection(
                children = children,
                selectedIndex = selectedIndex,
                availableMonths = availableMonths,
                monthKey = monthKey,
                isFromCache = isFromCache,
            )
        }
    }

    private fun computeMonthsForChild(summary: ChildSummary): List<String> {
        val keys = summary.monthlyAttendance.keys.sorted()
        return if (keys.isNotEmpty()) keys else ParentUiState.AVAILABLE_MONTHS
    }

    private suspend fun loadAttendanceFromSource(childId: String, month: String) {
        val (summary, state) = loadAttendanceStateForChild(dataSource, childId, month, crashReporter)
        _uiState.update { it.copy(attendanceByMonth = summary, attendanceState = state) }
    }

    private fun setAllSectionsLoading() {
        _uiState.update { it.withAllSectionsLoading() }
    }

    private fun localizedString(@StringRes resId: Int): String =
        getApplication<Application>().localizedString(_uiState.value.language, resId)

    private fun localizedFormattedString(@StringRes resId: Int, vararg args: Any): String =
        getApplication<Application>().localizedFormattedString(_uiState.value.language, resId, *args)

    override fun onCleared() {
        super.onCleared()
        observationJob?.cancel()
        feedbackController.clearAll()
        connectivityMonitor.stop()
        adsController.stopBannerRefreshLoop()
        (dataSource as? FirestoreParentDataSource)?.close()
        (dataSource as? SwitchableParentDataSource)?.close()
    }

    fun createLinkCheckRunner(): LinkCheckRunner = LinkCheckRunner(
        gateway = FirebaseLinkCheckGateway(getApplication(), featureFlagsGateway),
        crashReporter = crashReporter,
        nowProvider = nowProvider,
    )

    companion object {
        private const val KEY_LAST_TAB = "parent_last_tab"
        private const val KEY_SELECTED_CHILD_ID = "parent_selected_child_id"
    }
}
