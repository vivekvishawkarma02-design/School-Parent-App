package com.example.parent.ads

import android.app.Activity
import android.content.Context
import com.example.parent.BuildConfig
import com.google.android.ump.ConsentDebugSettings
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ParentConsentSnapshot(
    val canRequestAds: Boolean = false,
    val isPrivacyOptionsRequired: Boolean = false,
    val hasCompletedInitialCheck: Boolean = false,
    val useNonPersonalizedAdsOnly: Boolean = false,
    val statusLabel: String = "Pending",
    val debugGeography: DebugConsentGeography = DebugConsentGeography.DISABLED,
)

/**
 * UMP consent wrapper implementing [AdConsentGateway] and exposing diagnostic status labels
 * and non-personalized-ads safety fallback when consent is restricted.
 */
class ConsentManager(
    context: Context,
    private val isDebugBuild: Boolean = BuildConfig.DEBUG,
) : AdConsentGateway {

    private val consentInformation: ConsentInformation? =
        runCatching { UserMessagingPlatform.getConsentInformation(context) }.getOrNull()

    private val _snapshot = MutableStateFlow(
        ParentConsentSnapshot(
            canRequestAds = false,
            isPrivacyOptionsRequired = isPrivacyRequired(consentInformation),
            hasCompletedInitialCheck = false,
            useNonPersonalizedAdsOnly = false,
            statusLabel = "Pending",
        ),
    )
    val snapshot: StateFlow<ParentConsentSnapshot> = _snapshot.asStateFlow()

    private val _consentState = MutableStateFlow(
        AdConsentState(
            canRequestAds = false,
            isPrivacyOptionsRequired = _snapshot.value.isPrivacyOptionsRequired,
            hasCompletedInitialCheck = false,
        ),
    )
    override val consentState: StateFlow<AdConsentState> = _consentState.asStateFlow()

    override fun refreshConsentOnLaunch(activity: Activity, onReady: () -> Unit) {
        val info = consentInformation
        if (info == null) {
            updateSnapshot(
                canRequestAds = false,
                isPrivacyOptionsRequired = false,
                hasCompletedInitialCheck = true,
                statusLabel = "Unavailable",
                useNpa = false,
            )
            onReady()
            return
        }

        val params = buildConsentRequestParameters(activity)
        runCatching {
            info.requestConsentInfoUpdate(
                activity,
                params,
                {
                    UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { formError ->
                        syncFromConsentInformation(info, errorSummary = formError?.message)
                        onReady()
                    }
                },
                { requestError ->
                    syncFromConsentInformation(info, errorSummary = requestError.message)
                    onReady()
                },
            )
        }.onFailure {
            syncFromConsentInformation(info, errorSummary = it.javaClass.simpleName)
            onReady()
        }
    }

    override fun showPrivacyOptionsForm(activity: Activity) {
        val info = consentInformation ?: return
        runCatching {
            UserMessagingPlatform.showPrivacyOptionsForm(activity) {
                syncFromConsentInformation(info)
            }
        }
    }

    override fun setDebugGeography(mode: DebugConsentGeography, activity: Activity?) {
        if (!isDebugBuild) return
        _snapshot.value = _snapshot.value.copy(debugGeography = mode)
        _consentState.value = _consentState.value.copy(debugGeography = mode)
        if (activity != null) {
            runCatching { consentInformation?.reset() }
            refreshConsentOnLaunch(activity)
        }
    }

    private fun buildConsentRequestParameters(activity: Activity): ConsentRequestParameters {
        val builder = ConsentRequestParameters.Builder()
            .setTagForUnderAgeOfConsent(false)

        if (isDebugBuild && _snapshot.value.debugGeography != DebugConsentGeography.DISABLED) {
            val geographyValue = when (_snapshot.value.debugGeography) {
                DebugConsentGeography.EEA -> ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_EEA
                DebugConsentGeography.NOT_EEA -> ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_NOT_EEA
                DebugConsentGeography.DISABLED -> ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_DISABLED
            }
            val debugSettings = ConsentDebugSettings.Builder(activity)
                .setDebugGeography(geographyValue)
                .build()
            builder.setConsentDebugSettings(debugSettings)
        }
        return builder.build()
    }

    private fun syncFromConsentInformation(
        info: ConsentInformation,
        errorSummary: String? = null,
    ) {
        val canRequest = runCatching { info.canRequestAds() }.getOrDefault(false)
        val privacyRequired = isPrivacyRequired(info)
        val consentStatus = runCatching { info.consentStatus }.getOrDefault(ConsentInformation.ConsentStatus.UNKNOWN)
        val label = resolveConsentLabel(
            canRequestAds = canRequest,
            privacyRequired = privacyRequired,
            umpStatus = consentStatus,
            errorSummary = errorSummary,
        )
        val useNpa = canRequest &&
            privacyRequired &&
            consentStatus != ConsentInformation.ConsentStatus.NOT_REQUIRED

        updateSnapshot(
            canRequestAds = canRequest,
            isPrivacyOptionsRequired = privacyRequired,
            hasCompletedInitialCheck = true,
            statusLabel = label,
            useNpa = useNpa,
        )
    }

    private fun updateSnapshot(
        canRequestAds: Boolean,
        isPrivacyOptionsRequired: Boolean,
        hasCompletedInitialCheck: Boolean,
        statusLabel: String,
        useNpa: Boolean,
    ) {
        val debugGeo = _snapshot.value.debugGeography
        _snapshot.value = ParentConsentSnapshot(
            canRequestAds = canRequestAds,
            isPrivacyOptionsRequired = isPrivacyOptionsRequired,
            hasCompletedInitialCheck = hasCompletedInitialCheck,
            useNonPersonalizedAdsOnly = useNpa,
            statusLabel = statusLabel,
            debugGeography = debugGeo,
        )
        _consentState.value = AdConsentState(
            canRequestAds = canRequestAds,
            isPrivacyOptionsRequired = isPrivacyOptionsRequired,
            hasCompletedInitialCheck = hasCompletedInitialCheck,
            debugGeography = debugGeo,
        )
    }

    private fun isPrivacyRequired(info: ConsentInformation?): Boolean {
        if (info == null) return false
        return runCatching {
            info.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        }.getOrDefault(false)
    }

    companion object {
        @Volatile
        private var sharedInstance: ConsentManager? = null

        fun shared(
            context: Context,
            isDebugBuild: Boolean = BuildConfig.DEBUG,
        ): ConsentManager {
            return sharedInstance ?: synchronized(this) {
                sharedInstance ?: ConsentManager(context.applicationContext, isDebugBuild)
                    .also { sharedInstance = it }
            }
        }

        fun resolveConsentLabel(
            canRequestAds: Boolean,
            privacyRequired: Boolean,
            umpStatus: Int,
            errorSummary: String? = null,
        ): String {
            if (!errorSummary.isNullOrBlank() && !canRequestAds) {
                return "Blocked ($errorSummary)"
            }
            return when {
                !canRequestAds -> "Blocked (Consent not granted)"
                umpStatus == ConsentInformation.ConsentStatus.NOT_REQUIRED || !privacyRequired ->
                    "Not required"
                umpStatus == ConsentInformation.ConsentStatus.OBTAINED -> "Granted"
                else -> "Granted (NPA)"
            }
        }
    }
}
