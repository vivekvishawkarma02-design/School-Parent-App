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

enum class DebugConsentGeography {
    DISABLED,
    EEA,
    NOT_EEA,
}

data class AdConsentState(
    val canRequestAds: Boolean = false,
    val isPrivacyOptionsRequired: Boolean = false,
    val hasCompletedInitialCheck: Boolean = false,
    val debugGeography: DebugConsentGeography = DebugConsentGeography.DISABLED,
)

interface AdConsentGateway {
    val consentState: StateFlow<AdConsentState>
    fun refreshConsentOnLaunch(activity: Activity, onReady: () -> Unit = {})
    fun showPrivacyOptionsForm(activity: Activity)
    fun setDebugGeography(mode: DebugConsentGeography, activity: Activity? = null)
}

/**
 * Wraps Google User Messaging Platform (UMP) consent handling.
 * - Parent app: never tags users as under age of consent or child-directed.
 * - Blocks ad requests until canRequestAds is true.
 * - Shows consent form only when required (EEA/UK); non-EEA (e.g., India) skips prompt cleanly.
 */
class UmpAdConsentManager(
    context: Context,
    private val isDebugBuild: Boolean = BuildConfig.DEBUG,
) : AdConsentGateway {

    private val consentInformation: ConsentInformation? =
        runCatching { UserMessagingPlatform.getConsentInformation(context) }.getOrNull()

    private val _consentState = MutableStateFlow(
        AdConsentState(
            canRequestAds = false,
            isPrivacyOptionsRequired = isPrivacyRequired(consentInformation),
            hasCompletedInitialCheck = false,
        ),
    )
    override val consentState: StateFlow<AdConsentState> = _consentState.asStateFlow()

    override fun refreshConsentOnLaunch(activity: Activity, onReady: () -> Unit) {
        val info = consentInformation
        if (info == null) {
            _consentState.value = _consentState.value.copy(
                canRequestAds = false,
                isPrivacyOptionsRequired = false,
                hasCompletedInitialCheck = true,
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
                    UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) {
                        syncFromConsentInformation(info)
                        onReady()
                    }
                },
                {
                    syncFromConsentInformation(info)
                    onReady()
                },
            )
        }.onFailure {
            syncFromConsentInformation(info)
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
        _consentState.value = _consentState.value.copy(debugGeography = mode)
        if (activity != null) {
            runCatching { consentInformation?.reset() }
            refreshConsentOnLaunch(activity)
        }
    }

    private fun buildConsentRequestParameters(activity: Activity): ConsentRequestParameters {
        val builder = ConsentRequestParameters.Builder()
            .setTagForUnderAgeOfConsent(false)

        if (isDebugBuild && _consentState.value.debugGeography != DebugConsentGeography.DISABLED) {
            val geographyValue = when (_consentState.value.debugGeography) {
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

    private fun syncFromConsentInformation(info: ConsentInformation) {
        _consentState.value = _consentState.value.copy(
            canRequestAds = runCatching { info.canRequestAds() }.getOrDefault(false),
            isPrivacyOptionsRequired = isPrivacyRequired(info),
            hasCompletedInitialCheck = true,
        )
    }

    private fun isPrivacyRequired(info: ConsentInformation?): Boolean {
        if (info == null) return false
        return runCatching {
            info.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        }.getOrDefault(false)
    }
}
