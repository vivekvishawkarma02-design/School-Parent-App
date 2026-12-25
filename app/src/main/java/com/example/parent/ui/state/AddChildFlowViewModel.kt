package com.example.parent.ui.state

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.parent.R
import com.example.parent.data.ChildJoinTokenResolver
import com.example.parent.data.ConfirmedSchool
import com.example.parent.data.DemoJoinedChildrenRegistry
import com.example.parent.data.FirebaseParentLinkCodeClient
import com.example.parent.data.FirebaseSchoolLookupClient
import com.example.parent.data.LinkChildOutcome
import com.example.parent.data.LinkCodeRateLimiter
import com.example.parent.data.LinkCodeValidator
import com.example.parent.data.LinkErrorCode
import com.example.parent.data.LinkFlowErrorMapper
import com.example.parent.data.MappedLinkError
import com.example.parent.data.ParentLinkCodeClient
import com.example.parent.data.ParentLinkCoordinator
import com.example.parent.data.ParentPreferences
import com.example.parent.data.PreferencesRepository
import com.example.parent.data.PrepareLinkOutcome
import com.example.parent.data.ResolvedChildJoinToken
import com.example.parent.data.SchoolCodeNormalizer
import com.example.parent.data.SchoolLookupClient
import com.example.parent.data.SchoolLookupDiagnosticsStore
import com.example.parent.data.SchoolLookupResult
import com.example.parent.data.SchoolOrgRecord
import com.example.parent.diagnostics.CrashReporter
import com.example.parent.model.AppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex

enum class AddChildStep {
    SCHOOL_CODE,
    CHILD_CODE,
    ADVANCED_FULL_TOKEN,
}

data class AddChildCompletedEvent(
    val childId: String,
    val isDemo: Boolean,
    val message: String,
    val childFirstName: String = "",
)

data class AddChildFlowUiState(
    val step: AddChildStep = AddChildStep.SCHOOL_CODE,
    val schoolCodeInput: String = "",
    val hasHyphenInSchoolCode: Boolean = false,
    val isLookingUpSchool: Boolean = false,
    val pendingSchoolConfirmation: SchoolOrgRecord? = null,
    val confirmedSchool: ConfirmedSchool? = null,
    val schoolError: MappedLinkError? = null,
    val childCodeInput: String = "",
    val advancedTokenInput: String = "",
    val isSubmittingChild: Boolean = false,
    val childError: MappedLinkError? = null,
    val cooldownRemainingMinutes: Int = 0,
    val cooldownRemainingSeconds: Int = 0,
    val cooldownTier: Int = 0,
    val wrongAttempts: Int = 0,
    val showDialog: Boolean = false,
    val completedEvent: AddChildCompletedEvent? = null,
)

/**
 * Dedicated ViewModel managing the 2-step Add Child flow (`School Code` -> `Child Code`) plus
 * the `Advanced / I have a full link code` fallback, keeping [ParentAppViewModel] untouched.
 */
class AddChildFlowViewModel(
    application: Application,
    private val schoolLookupClient: SchoolLookupClient,
    private val linkCodeClient: ParentLinkCodeClient,
    private val preferences: ParentPreferences?,
    private val crashReporter: CrashReporter? = null,
    private val nowProvider: () -> Long = System::currentTimeMillis,
    private val elapsedRealtimeProvider: () -> Long = SystemClock::elapsedRealtime,
) : AndroidViewModel(application) {

    constructor(application: Application) : this(
        application = application,
        schoolLookupClient = FirebaseSchoolLookupClient(context = application),
        linkCodeClient = FirebaseParentLinkCodeClient(context = application),
        preferences = PreferencesRepository(application),
    )

    private val linkCoordinator = ParentLinkCoordinator(
        client = linkCodeClient,
        crashReporter = crashReporter,
        nowProvider = nowProvider,
    )

    private val mutableUiState = MutableStateFlow(AddChildFlowUiState())
    val uiState: StateFlow<AddChildFlowUiState> = mutableUiState.asStateFlow()

    private val actionMutex = Mutex()
    private var cooldownState: LinkCodeRateLimiter.CooldownState = LinkCodeRateLimiter.CooldownState()

    init {
        viewModelScope.launch {
            preferences?.confirmedSchoolFlow?.collect { savedSchool ->
                val current = mutableUiState.value
                val nextStep = when {
                    current.step == AddChildStep.ADVANCED_FULL_TOKEN -> AddChildStep.ADVANCED_FULL_TOKEN
                    savedSchool != null -> AddChildStep.CHILD_CODE
                    else -> AddChildStep.SCHOOL_CODE
                }
                mutableUiState.value = current.copy(
                    confirmedSchool = savedSchool,
                    step = nextStep,
                )
                if (savedSchool != null &&
                    SchoolLookupDiagnosticsStore.current().lookupResultLabel == "NOT_RUN"
                ) {
                    SchoolLookupDiagnosticsStore.recordLookup(
                        schoolCodeEntered = savedSchool.code,
                        orgId = savedSchool.orgId,
                        schoolName = savedSchool.name,
                        resultLabel = "CONFIRMED_SAVED",
                        nowMs = nowProvider(),
                    )
                }
            }
        }
        viewModelScope.launch {
            val prefs = preferences ?: return@launch
            combine(
                prefs.linkWrongAttemptsFlow,
                prefs.linkCooldownTierFlow,
                prefs.linkCooldownAnchorElapsedMsFlow,
                prefs.linkCooldownDurationMsFlow,
            ) { attempts, tier, anchor, duration ->
                LinkCodeRateLimiter.CooldownState(
                    wrongAttempts = attempts,
                    escalationTier = tier,
                    anchorElapsedMs = anchor,
                    durationMs = duration,
                )
            }.collect { loaded ->
                val elapsedNow = elapsedRealtimeProvider()
                cooldownState = if (LinkCodeRateLimiter.needsRebootReanchor(elapsedNow, loaded)) {
                    val reanchored = LinkCodeRateLimiter.reanchorAfterReboot(loaded, elapsedNow)
                    prefs.setLinkCooldownState(
                        wrongAttempts = reanchored.wrongAttempts,
                        escalationTier = reanchored.escalationTier,
                        anchorElapsedMs = reanchored.anchorElapsedMs,
                        durationMs = reanchored.durationMs,
                    )
                    reanchored
                } else {
                    loaded
                }
                refreshCooldownDisplay()
            }
        }
    }

    fun refreshCooldownDisplay() {
        val elapsedNow = elapsedRealtimeProvider()
        val remSec = LinkCodeRateLimiter.remainingSecondsCeil(elapsedNow, cooldownState)
        val remMin = LinkCodeRateLimiter.remainingMinutesCeil(elapsedNow, cooldownState)
        mutableUiState.value = mutableUiState.value.copy(
            cooldownRemainingSeconds = remSec,
            cooldownRemainingMinutes = remMin,
            cooldownTier = cooldownState.escalationTier,
            wrongAttempts = cooldownState.wrongAttempts,
        )
    }

    fun openAddChildDialog() {
        val current = mutableUiState.value
        val elapsedNow = elapsedRealtimeProvider()
        val remSec = LinkCodeRateLimiter.remainingSecondsCeil(elapsedNow, cooldownState)
        val remMin = LinkCodeRateLimiter.remainingMinutesCeil(elapsedNow, cooldownState)
        mutableUiState.value = current.copy(
            showDialog = true,
            step = if (current.confirmedSchool != null) AddChildStep.CHILD_CODE else AddChildStep.SCHOOL_CODE,
            pendingSchoolConfirmation = null,
            schoolError = null,
            childError = null,
            cooldownRemainingSeconds = remSec,
            cooldownRemainingMinutes = remMin,
            cooldownTier = cooldownState.escalationTier,
            wrongAttempts = cooldownState.wrongAttempts,
        )
    }

    fun dismissAddChildDialog() {
        val current = mutableUiState.value
        mutableUiState.value = current.copy(
            showDialog = false,
            pendingSchoolConfirmation = null,
            schoolError = null,
            childError = null,
            isLookingUpSchool = false,
            isSubmittingChild = false,
            step = if (current.confirmedSchool != null) AddChildStep.CHILD_CODE else AddChildStep.SCHOOL_CODE,
        )
    }

    fun onSchoolCodeInputChange(raw: String) {
        val hasHyphen = SchoolCodeNormalizer.hasHyphen(raw)
        val normalized = SchoolCodeNormalizer.normalizeInputForTyping(raw)
        mutableUiState.value = mutableUiState.value.copy(
            schoolCodeInput = normalized,
            hasHyphenInSchoolCode = hasHyphen,
            schoolError = null,
        )
    }

    fun findSchool(
        language: AppLanguage,
        isOnline: Boolean,
        isDemoSession: Boolean,
    ) {
        val current = mutableUiState.value
        if (current.isLookingUpSchool || current.isSubmittingChild) return
        val validation = SchoolCodeNormalizer.validate(current.schoolCodeInput)
        if (validation !is SchoolCodeNormalizer.ValidationResult.Valid) {
            val mapped = LinkFlowErrorMapper.formatWithCode(
                context = getApplication(),
                language = language,
                errorCode = LinkErrorCode.SCHOOL_INVALID_FORMAT,
            )
            SchoolLookupDiagnosticsStore.recordLookup(
                schoolCodeEntered = current.schoolCodeInput,
                resultLabel = "INVALID_FORMAT",
                errorCode = mapped.errorCode.code,
                nowMs = nowProvider(),
            )
            mutableUiState.value = current.copy(schoolError = mapped)
            return
        }

        val cleanCode = validation.normalizedCode
        if (isDemoSession) {
            if (SchoolCodeNormalizer.normalize(cleanCode) == SchoolCodeNormalizer.DEMO_SCHOOL_CODE) {
                val demoRecord = SchoolOrgRecord(
                    code = SchoolCodeNormalizer.DEMO_SCHOOL_CODE,
                    orgId = SchoolCodeNormalizer.DEMO_SCHOOL_ORG_ID,
                    name = SchoolCodeNormalizer.DEMO_SCHOOL_NAME,
                )
                SchoolLookupDiagnosticsStore.recordLookup(
                    schoolCodeEntered = SchoolCodeNormalizer.DEMO_SCHOOL_CODE,
                    orgId = demoRecord.orgId,
                    schoolName = demoRecord.name,
                    resultLabel = "DEMO_FOUND",
                    nowMs = nowProvider(),
                )
                mutableUiState.value = current.copy(
                    schoolCodeInput = SchoolCodeNormalizer.DEMO_SCHOOL_CODE,
                    pendingSchoolConfirmation = demoRecord,
                    schoolError = null,
                )
            } else {
                val mapped = LinkFlowErrorMapper.formatWithCode(
                    context = getApplication(),
                    language = language,
                    errorCode = LinkErrorCode.SCHOOL_NOT_FOUND,
                )
                SchoolLookupDiagnosticsStore.recordLookup(
                    schoolCodeEntered = cleanCode,
                    resultLabel = "DEMO_NOT_FOUND",
                    errorCode = mapped.errorCode.code,
                    nowMs = nowProvider(),
                )
                mutableUiState.value = current.copy(
                    schoolCodeInput = cleanCode,
                    schoolError = mapped,
                )
            }
            return
        }

        if (!isOnline) {
            val mapped = LinkFlowErrorMapper.formatWithCode(
                context = getApplication(),
                language = language,
                errorCode = LinkErrorCode.OFFLINE_OR_TIMEOUT,
            )
            SchoolLookupDiagnosticsStore.recordLookup(
                schoolCodeEntered = cleanCode,
                resultLabel = "OFFLINE",
                errorCode = mapped.errorCode.code,
                nowMs = nowProvider(),
            )
            mutableUiState.value = current.copy(
                schoolCodeInput = cleanCode,
                schoolError = mapped,
            )
            return
        }

        if (!actionMutex.tryLock()) return
        viewModelScope.launch {
            try {
                mutableUiState.value = mutableUiState.value.copy(
                    schoolCodeInput = cleanCode,
                    isLookingUpSchool = true,
                    schoolError = null,
                    pendingSchoolConfirmation = null,
                )
                when (val result = schoolLookupClient.lookupSchoolByCode(cleanCode)) {
                    is SchoolLookupResult.Found -> {
                        SchoolLookupDiagnosticsStore.recordLookup(
                            schoolCodeEntered = cleanCode,
                            orgId = result.record.orgId,
                            schoolName = result.record.name,
                            resultLabel = "FOUND",
                            nowMs = nowProvider(),
                        )
                        mutableUiState.value = mutableUiState.value.copy(
                            isLookingUpSchool = false,
                            pendingSchoolConfirmation = result.record,
                            schoolError = null,
                        )
                    }
                    else -> {
                        val mapped = LinkFlowErrorMapper.fromSchoolLookupResult(
                            context = getApplication(),
                            language = language,
                            result = result,
                        )
                        val label = when (result) {
                            SchoolLookupResult.NotFound -> "NOT_FOUND"
                            SchoolLookupResult.PermissionDenied -> "PERMISSION_DENIED"
                            SchoolLookupResult.NotConfigured -> "NOT_CONFIGURED"
                            SchoolLookupResult.Offline -> "OFFLINE"
                            SchoolLookupResult.Error -> "ERROR"
                            is SchoolLookupResult.Found -> "FOUND"
                        }
                        SchoolLookupDiagnosticsStore.recordLookup(
                            schoolCodeEntered = cleanCode,
                            resultLabel = label,
                            errorCode = mapped?.errorCode?.code.orEmpty(),
                            nowMs = nowProvider(),
                        )
                        mutableUiState.value = mutableUiState.value.copy(
                            isLookingUpSchool = false,
                            schoolError = mapped,
                        )
                    }
                }
            } finally {
                if (actionMutex.isLocked) actionMutex.unlock()
            }
        }
    }

    fun confirmPendingSchool() {
        val pending = mutableUiState.value.pendingSchoolConfirmation ?: return
        val confirmed = ConfirmedSchool(
            orgId = pending.orgId,
            name = pending.name,
            code = pending.code,
        )
        SchoolLookupDiagnosticsStore.recordLookup(
            schoolCodeEntered = pending.code,
            orgId = pending.orgId,
            schoolName = pending.name,
            resultLabel = "CONFIRMED",
            nowMs = nowProvider(),
        )
        mutableUiState.value = mutableUiState.value.copy(
            confirmedSchool = confirmed,
            pendingSchoolConfirmation = null,
            schoolError = null,
            childError = null,
            step = AddChildStep.CHILD_CODE,
        )
        viewModelScope.launch {
            preferences?.setConfirmedSchool(confirmed)
        }
    }

    fun rejectPendingSchool() {
        mutableUiState.value = mutableUiState.value.copy(
            pendingSchoolConfirmation = null,
        )
    }

    fun changeSchool() {
        mutableUiState.value = mutableUiState.value.copy(
            confirmedSchool = null,
            pendingSchoolConfirmation = null,
            schoolError = null,
            childCodeInput = "",
            childError = null,
            step = AddChildStep.SCHOOL_CODE,
        )
        viewModelScope.launch {
            preferences?.clearConfirmedSchool()
        }
    }

    fun openAdvancedFullToken() {
        mutableUiState.value = mutableUiState.value.copy(
            step = AddChildStep.ADVANCED_FULL_TOKEN,
            schoolError = null,
            childError = null,
            pendingSchoolConfirmation = null,
        )
    }

    fun returnToTwoStepFlow() {
        val current = mutableUiState.value
        mutableUiState.value = current.copy(
            step = if (current.confirmedSchool != null) AddChildStep.CHILD_CODE else AddChildStep.SCHOOL_CODE,
            childError = null,
            schoolError = null,
        )
    }

    fun onChildCodeInputChange(raw: String, isDemoSession: Boolean = false) {
        val allowDemoLength = isDemoSession ||
            mutableUiState.value.confirmedSchool?.orgId == SchoolCodeNormalizer.DEMO_SCHOOL_ORG_ID
        val formatted = ChildJoinTokenResolver.formatChildInputForDisplay(
            raw = raw,
            isDemoMode = allowDemoLength,
        )
        val elapsedNow = elapsedRealtimeProvider()
        val remSec = LinkCodeRateLimiter.remainingSecondsCeil(elapsedNow, cooldownState)
        val remMin = LinkCodeRateLimiter.remainingMinutesCeil(elapsedNow, cooldownState)
        mutableUiState.value = mutableUiState.value.copy(
            childCodeInput = formatted,
            childError = null,
            cooldownRemainingSeconds = remSec,
            cooldownRemainingMinutes = remMin,
        )
    }

    fun onAdvancedTokenInputChange(raw: String) {
        val folded = SchoolCodeNormalizer.foldTextForCodes(raw)
        val normalized = LinkCodeValidator.normalizeInput(folded)
        val elapsedNow = elapsedRealtimeProvider()
        val remSec = LinkCodeRateLimiter.remainingSecondsCeil(elapsedNow, cooldownState)
        val remMin = LinkCodeRateLimiter.remainingMinutesCeil(elapsedNow, cooldownState)
        mutableUiState.value = mutableUiState.value.copy(
            advancedTokenInput = normalized,
            childError = null,
            cooldownRemainingSeconds = remSec,
            cooldownRemainingMinutes = remMin,
        )
    }

    fun submitChildCode(
        guardianUid: String?,
        isOnline: Boolean,
        isDemoSession: Boolean,
        alreadyLinkedChildKeys: Set<String>,
        language: AppLanguage,
    ) {
        val current = mutableUiState.value
        val resolved = ChildJoinTokenResolver.resolve(
            rawInput = current.childCodeInput,
            confirmedSchool = current.confirmedSchool,
            isDemoMode = isDemoSession,
        )
        handleResolvedSubmission(
            resolved = resolved,
            guardianUid = guardianUid,
            isOnline = isOnline,
            isDemoSession = isDemoSession,
            alreadyLinkedChildKeys = alreadyLinkedChildKeys,
            language = language,
        )
    }

    fun submitAdvancedFullToken(
        guardianUid: String?,
        isOnline: Boolean,
        isDemoSession: Boolean,
        alreadyLinkedChildKeys: Set<String>,
        language: AppLanguage,
    ) {
        val current = mutableUiState.value
        val resolved = ChildJoinTokenResolver.resolve(
            rawInput = current.advancedTokenInput,
            confirmedSchool = null,
            isDemoMode = isDemoSession,
        )
        handleResolvedSubmission(
            resolved = resolved,
            guardianUid = guardianUid,
            isOnline = isOnline,
            isDemoSession = isDemoSession,
            alreadyLinkedChildKeys = alreadyLinkedChildKeys,
            language = language,
        )
    }

    private fun handleResolvedSubmission(
        resolved: ResolvedChildJoinToken,
        guardianUid: String?,
        isOnline: Boolean,
        isDemoSession: Boolean,
        alreadyLinkedChildKeys: Set<String>,
        language: AppLanguage,
    ) {
        val current = mutableUiState.value
        if (current.isSubmittingChild || current.isLookingUpSchool) return

        val app = getApplication<Application>()
        val preValidationError = when (resolved) {
            ResolvedChildJoinToken.Empty,
            ResolvedChildJoinToken.InvalidFormat,
            -> LinkFlowErrorMapper.formatWithCode(app, language, LinkErrorCode.CHILD_INVALID_FORMAT)
            ResolvedChildJoinToken.MissingSchool ->
                LinkFlowErrorMapper.formatWithCode(app, language, LinkErrorCode.SCHOOL_INVALID_FORMAT)
            is ResolvedChildJoinToken.SchoolMismatch ->
                LinkFlowErrorMapper.formatWithCode(app, language, LinkErrorCode.SCHOOL_MISMATCH)
            ResolvedChildJoinToken.AmbiguousCharacters ->
                LinkFlowErrorMapper.formatWithCode(app, language, LinkErrorCode.AMBIGUOUS_CHARACTERS)
            is ResolvedChildJoinToken.Ready -> null
        }
        if (preValidationError != null) {
            val mismatchOrgId = (resolved as? ResolvedChildJoinToken.SchoolMismatch)?.tokenOrgId.orEmpty()
            SchoolLookupDiagnosticsStore.recordErrorCodeOnly(
                errorCode = preValidationError.errorCode.code,
                orgId = mismatchOrgId,
                nowMs = nowProvider(),
            )
            mutableUiState.value = current.copy(childError = preValidationError)
            return
        }

        val ready = resolved as ResolvedChildJoinToken.Ready
        if (isDemoSession) {
            if (ready.isDemoToken) {
                val added = DemoJoinedChildrenRegistry.addDemoChildFromJoinCode(
                    schoolNameEn = current.confirmedSchool?.name ?: SchoolCodeNormalizer.DEMO_SCHOOL_NAME,
                )
                SchoolLookupDiagnosticsStore.recordLookup(
                    schoolCodeEntered = current.confirmedSchool?.code
                        ?: SchoolCodeNormalizer.DEMO_SCHOOL_CODE,
                    orgId = ready.orgId,
                    schoolName = current.confirmedSchool?.name ?: SchoolCodeNormalizer.DEMO_SCHOOL_NAME,
                    resultLabel = "DEMO_LINKED",
                    nowMs = nowProvider(),
                )
                val firstName = LinkCodeValidator.extractFirstName(
                    added.nameEn.ifBlank { added.nameHi },
                )
                val successMsg = if (firstName.isNotEmpty()) {
                    app.localizedFormattedString(language, R.string.add_child_named_success_banner, firstName)
                } else {
                    app.localizedString(language, R.string.add_child_success_banner)
                }
                mutableUiState.value = current.copy(
                    childCodeInput = "",
                    advancedTokenInput = "",
                    childError = null,
                    showDialog = false,
                    completedEvent = AddChildCompletedEvent(
                        childId = added.id,
                        isDemo = true,
                        message = successMsg,
                        childFirstName = firstName,
                    ),
                )
            } else {
                val mapped = LinkFlowErrorMapper.formatWithCode(app, language, LinkErrorCode.CODE_NOT_FOUND)
                SchoolLookupDiagnosticsStore.recordErrorCodeOnly(mapped.errorCode.code, ready.orgId, nowProvider())
                mutableUiState.value = current.copy(childError = mapped)
            }
            return
        }

        val uid = guardianUid?.trim().orEmpty()
        if (uid.isBlank()) {
            val mapped = LinkFlowErrorMapper.formatWithCode(app, language, LinkErrorCode.UNKNOWN)
            SchoolLookupDiagnosticsStore.recordErrorCodeOnly(mapped.errorCode.code, ready.orgId, nowProvider())
            mutableUiState.value = current.copy(childError = mapped)
            return
        }

        if (!actionMutex.tryLock()) return
        viewModelScope.launch {
            try {
                mutableUiState.value = mutableUiState.value.copy(
                    isSubmittingChild = true,
                    childError = null,
                )
                val latestAttempts = preferences?.linkWrongAttemptsFlow?.firstOrNull() ?: cooldownState.wrongAttempts
                val latestTier = preferences?.linkCooldownTierFlow?.firstOrNull() ?: cooldownState.escalationTier
                val latestAnchor = preferences?.linkCooldownAnchorElapsedMsFlow?.firstOrNull()
                    ?: cooldownState.anchorElapsedMs
                val latestDuration = preferences?.linkCooldownDurationMsFlow?.firstOrNull()
                    ?: cooldownState.durationMs
                var latestState = LinkCodeRateLimiter.CooldownState(
                    wrongAttempts = latestAttempts,
                    escalationTier = latestTier,
                    anchorElapsedMs = latestAnchor,
                    durationMs = latestDuration,
                )
                val elapsedNow = elapsedRealtimeProvider()
                if (LinkCodeRateLimiter.needsRebootReanchor(elapsedNow, latestState)) {
                    latestState = LinkCodeRateLimiter.reanchorAfterReboot(latestState, elapsedNow)
                    preferences?.setLinkCooldownState(
                        wrongAttempts = latestState.wrongAttempts,
                        escalationTier = latestState.escalationTier,
                        anchorElapsedMs = latestState.anchorElapsedMs,
                        durationMs = latestState.durationMs,
                    )
                }
                cooldownState = latestState

                // Enforce monotonic elapsedRealtime cooldown BEFORE touching Firestore.
                if (LinkCodeRateLimiter.isLockedOut(elapsedNow, cooldownState)) {
                    val remSec = LinkCodeRateLimiter.remainingSecondsCeil(elapsedNow, cooldownState)
                    val remMin = LinkCodeRateLimiter.remainingMinutesCeil(elapsedNow, cooldownState)
                    val mapped = LinkFlowErrorMapper.fromPrepareOutcome(
                        app,
                        language,
                        PrepareLinkOutcome.RateLimited(remainingMinutes = remMin, remainingSeconds = remSec),
                    )
                    SchoolLookupDiagnosticsStore.recordErrorCodeOnly(
                        errorCode = mapped?.errorCode?.code.orEmpty(),
                        orgId = ready.orgId,
                        nowMs = nowProvider(),
                    )
                    mutableUiState.value = mutableUiState.value.copy(
                        isSubmittingChild = false,
                        childError = mapped,
                        cooldownRemainingSeconds = remSec,
                        cooldownRemainingMinutes = remMin,
                        cooldownTier = cooldownState.escalationTier,
                        wrongAttempts = cooldownState.wrongAttempts,
                    )
                    return@launch
                }

                var rateLimitedOutcome: PrepareLinkOutcome.RateLimited? = null
                val prepareOutcome = linkCoordinator.prepareLinkConfirmation(
                    rawToken = ready.fullToken,
                    guardianUid = uid,
                    isOnline = isOnline,
                    alreadyLinkedChildKeys = alreadyLinkedChildKeys,
                    currentAttempts = 0,
                    cooldownUntilMs = 0L,
                    onRateLimitStateChanged = { _, _ ->
                        val failElapsed = elapsedRealtimeProvider()
                        val nextState = LinkCodeRateLimiter.recordFailureMonotonic(cooldownState, failElapsed)
                        cooldownState = nextState
                        preferences?.setLinkCooldownState(
                            wrongAttempts = nextState.wrongAttempts,
                            escalationTier = nextState.escalationTier,
                            anchorElapsedMs = nextState.anchorElapsedMs,
                            durationMs = nextState.durationMs,
                        )
                        preferences?.setLinkWrongAttempts(nextState.wrongAttempts)
                        val remSec = LinkCodeRateLimiter.remainingSecondsCeil(failElapsed, nextState)
                        val remMin = LinkCodeRateLimiter.remainingMinutesCeil(failElapsed, nextState)
                        if (remSec > 0) {
                            rateLimitedOutcome = PrepareLinkOutcome.RateLimited(
                                remainingMinutes = remMin,
                                remainingSeconds = remSec,
                            )
                        }
                        mutableUiState.value = mutableUiState.value.copy(
                            cooldownRemainingSeconds = remSec,
                            cooldownRemainingMinutes = remMin,
                            cooldownTier = nextState.escalationTier,
                            wrongAttempts = nextState.wrongAttempts,
                        )
                    },
                )
                val finalPrepareOutcome = rateLimitedOutcome ?: prepareOutcome

                when (finalPrepareOutcome) {
                    is PrepareLinkOutcome.ReadyToConfirm -> {
                        val prepared = finalPrepareOutcome.prepared
                        when (
                            val redeemOutcome = linkCoordinator.confirmAndRedeemLink(
                                prepared = prepared,
                                guardianUid = uid,
                                isOnline = isOnline,
                                onResetRateLimit = {
                                    cooldownState = LinkCodeRateLimiter.reset()
                                    preferences?.setLinkCooldownState(0, 0, 0L, 0L)
                                    preferences?.setLinkWrongAttempts(0)
                                    preferences?.setLinkCooldownUntilMs(0L)
                                },
                            )
                        ) {
                            is LinkChildOutcome.Success -> {
                                val linkedId = redeemOutcome.linkedSummary?.child?.id ?: prepared.childKey
                                preferences?.setSelectedChildId(linkedId)
                                val rawChildName = redeemOutcome.linkedSummary?.child?.nameEn
                                    ?.ifBlank { redeemOutcome.linkedSummary.child.nameHi }
                                    ?.ifBlank { prepared.childName }
                                    ?: prepared.childName
                                val firstName = LinkCodeValidator.extractFirstName(rawChildName)
                                val successMsg = if (firstName.isNotEmpty()) {
                                    app.localizedFormattedString(
                                        language,
                                        R.string.add_child_named_success_banner,
                                        firstName,
                                    )
                                } else {
                                    app.localizedString(language, R.string.add_child_success_banner)
                                }
                                SchoolLookupDiagnosticsStore.recordLookup(
                                    schoolCodeEntered = mutableUiState.value.confirmedSchool?.code
                                        ?: prepared.schoolDisplayName,
                                    orgId = prepared.orgId,
                                    schoolName = prepared.schoolDisplayName,
                                    resultLabel = "LINKED",
                                    nowMs = nowProvider(),
                                )
                                mutableUiState.value = mutableUiState.value.copy(
                                    isSubmittingChild = false,
                                    showDialog = false,
                                    childCodeInput = "",
                                    advancedTokenInput = "",
                                    childError = null,
                                    cooldownRemainingSeconds = 0,
                                    cooldownRemainingMinutes = 0,
                                    cooldownTier = 0,
                                    wrongAttempts = 0,
                                    completedEvent = AddChildCompletedEvent(
                                        childId = linkedId,
                                        isDemo = false,
                                        message = successMsg,
                                        childFirstName = firstName,
                                    ),
                                )
                            }
                            else -> {
                                val mapped = LinkFlowErrorMapper.fromRedeemOutcome(app, language, redeemOutcome)
                                SchoolLookupDiagnosticsStore.recordErrorCodeOnly(
                                    errorCode = mapped?.errorCode?.code.orEmpty(),
                                    orgId = ready.orgId,
                                    nowMs = nowProvider(),
                                )
                                mutableUiState.value = mutableUiState.value.copy(
                                    isSubmittingChild = false,
                                    childError = mapped,
                                )
                            }
                        }
                    }
                    else -> {
                        val mapped = LinkFlowErrorMapper.fromPrepareOutcome(app, language, finalPrepareOutcome)
                        val remMin = (finalPrepareOutcome as? PrepareLinkOutcome.RateLimited)?.remainingMinutes
                            ?: mutableUiState.value.cooldownRemainingMinutes
                        val remSec = (finalPrepareOutcome as? PrepareLinkOutcome.RateLimited)?.remainingSeconds
                            ?: mutableUiState.value.cooldownRemainingSeconds
                        SchoolLookupDiagnosticsStore.recordErrorCodeOnly(
                            errorCode = mapped?.errorCode?.code.orEmpty(),
                            orgId = ready.orgId,
                            nowMs = nowProvider(),
                        )
                        mutableUiState.value = mutableUiState.value.copy(
                            isSubmittingChild = false,
                            childError = mapped,
                            cooldownRemainingMinutes = remMin,
                            cooldownRemainingSeconds = remSec,
                        )
                    }
                }
            } finally {
                if (actionMutex.isLocked) actionMutex.unlock()
            }
        }
    }

    fun consumeCompletedEvent() {
        mutableUiState.value = mutableUiState.value.copy(completedEvent = null)
    }

    fun onSignedOut() {
        DemoJoinedChildrenRegistry.clear()
        SchoolLookupDiagnosticsStore.reset()
        cooldownState = LinkCodeRateLimiter.reset()
        mutableUiState.value = AddChildFlowUiState()
        viewModelScope.launch {
            preferences?.clearConfirmedSchool()
        }
    }
}
