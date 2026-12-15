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
 * Wraps [ConsentManager] so [ParentAppViewModel] and [AdManager] share a single UMP state.
 * - Parent app: tags childDirectedTreatment=false and underAgeOfConsent=false.
 * - Blocks ad requests until canRequestAds is true.
 * - Shows consent form only when required (EEA/UK); non-EEA (e.g., India) skips prompt cleanly.
 */
class UmpAdConsentManager(
    context: Context,
    isDebugBuild: Boolean = BuildConfig.DEBUG,
    private val delegate: ConsentManager = ConsentManager.shared(context, isDebugBuild),
) : AdConsentGateway {

    override val consentState: StateFlow<AdConsentState> = delegate.consentState

    override fun refreshConsentOnLaunch(activity: Activity, onReady: () -> Unit) {
        delegate.refreshConsentOnLaunch(activity, onReady)
    }

    override fun showPrivacyOptionsForm(activity: Activity) {
        delegate.showPrivacyOptionsForm(activity)
    }

    override fun setDebugGeography(mode: DebugConsentGeography, activity: Activity?) {
        delegate.setDebugGeography(mode, activity)
    }
}
