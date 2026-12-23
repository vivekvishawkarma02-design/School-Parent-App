package com.example.parent.data

import android.content.Context
import com.example.parent.BuildConfig
import com.example.parent.ads.AdsConfig
import com.example.parent.bus.BusConfigRegistry
import com.example.parent.bus.ParentBusConfig
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Shared Firebase Remote Config defaults so AdMob and data-source feature flags never overwrite
 * each other's in-app default values when calling `setDefaultsAsync`.
 */
object RemoteConfigDefaults {
    const val KEY_USE_FIRESTORE_DATA_SOURCE = "use_firestore_data_source"
    val DEFAULT_USE_FIRESTORE_DATA_SOURCE: Boolean
        get() = BuildConfig.USE_FIRESTORE_DATA_SOURCE
    const val KEY_APP_CHECK_ENABLED = "app_check_enabled"
    const val KEY_PRIVACY_POLICY_URL = "privacy_policy_url"
    const val KEY_TERMS_URL = "terms_url"
    const val KEY_SUPPORT_EMAIL = "support_email"
    val DEFAULT_APP_CHECK_ENABLED: Boolean
        get() = BuildConfig.APP_CHECK_ENABLED_DEFAULT

    fun allDefaults(): Map<String, Any> = buildMap {
        putAll(AdsConfig.defaultMap())
        putAll(com.example.parent.ads.ParentAdsConfig.defaultMap())
        putAll(ParentBusConfig.defaultMap())
        put(KEY_USE_FIRESTORE_DATA_SOURCE, DEFAULT_USE_FIRESTORE_DATA_SOURCE)
        put(KEY_APP_CHECK_ENABLED, DEFAULT_APP_CHECK_ENABLED)
        put(KEY_PRIVACY_POLICY_URL, BuildConfig.PRIVACY_POLICY_URL.trim())
        put(KEY_TERMS_URL, BuildConfig.TERMS_URL.trim())
        put(KEY_SUPPORT_EMAIL, BuildConfig.SUPPORT_EMAIL.trim())
    }
}

/**
 * Pure-Kotlin resolver for `use_firestore_data_source`:
 * - Missing FirebaseApp -> keep [buildConfigDefault] (release stays on Firestore path and shows setup-incomplete, never fake data).
 * - Any activated value sourced from remote (`VALUE_SOURCE_REMOTE`, either current fetch or SDK cache) ->
 *   authoritative, so remote `false` works as a kill switch even when [buildConfigDefault] is `true`.
 * - Otherwise (first launch / never fetched / static or default source) -> fall back to [buildConfigDefault].
 */
internal fun resolveUseFirestoreFromRemoteConfig(
    buildConfigDefault: Boolean,
    hasFirebaseApp: Boolean,
    fetchSucceeded: Boolean,
    activatedValue: Boolean?,
    isActivatedValueFromRemote: Boolean,
): Boolean {
    if (!hasFirebaseApp) return buildConfigDefault
    if (activatedValue != null && isActivatedValueFromRemote) {
        return activatedValue
    }
    return buildConfigDefault
}

data class LegalSupportConfig(
    val privacyPolicyUrl: String = sanitizeLegalUrl(BuildConfig.PRIVACY_POLICY_URL),
    val termsUrl: String = sanitizeLegalUrl(BuildConfig.TERMS_URL),
    val supportEmail: String = sanitizeSupportEmail(BuildConfig.SUPPORT_EMAIL),
) {
    companion object {
        private fun containsPlaceholderToken(value: String): Boolean =
            value.contains("[") ||
                value.contains("]") ||
                value.contains("{") ||
                value.contains("}") ||
                value.contains("YOUR_HOST_DOMAIN", ignoreCase = true) ||
                value.contains("PLACEHOLDER", ignoreCase = true)

        fun sanitizeLegalUrl(raw: String?): String {
            val trimmed = raw?.trim().orEmpty()
            return if (
                trimmed.startsWith("https://", ignoreCase = true) &&
                !containsPlaceholderToken(trimmed) &&
                !trimmed.contains(" ")
            ) {
                trimmed
            } else {
                ""
            }
        }

        fun sanitizeSupportEmail(raw: String?): String {
            val trimmed = raw?.trim().orEmpty()
            return if (
                trimmed.contains("@") &&
                !trimmed.contains(" ") &&
                !containsPlaceholderToken(trimmed) &&
                trimmed.length <= 120
            ) {
                trimmed
            } else {
                ""
            }
        }
    }
}

data class FeatureFlagsSnapshot(
    val useFirestore: Boolean,
    val appCheckEnabled: Boolean,
    val privacyPolicyUrl: String = LegalSupportConfig.sanitizeLegalUrl(BuildConfig.PRIVACY_POLICY_URL),
    val termsUrl: String = LegalSupportConfig.sanitizeLegalUrl(BuildConfig.TERMS_URL),
    val supportEmail: String = LegalSupportConfig.sanitizeSupportEmail(BuildConfig.SUPPORT_EMAIL),
    val busConfig: ParentBusConfig = ParentBusConfig(),
    val fetchSucceeded: Boolean = true,
    val errorMessage: String? = null,
    val firebaseAppMissing: Boolean = false,
) {
    fun toLegalSupportConfig(): LegalSupportConfig = LegalSupportConfig(
        privacyPolicyUrl = privacyPolicyUrl,
        termsUrl = termsUrl,
        supportEmail = supportEmail,
    )
}

interface FeatureFlagsGateway {
    suspend fun fetchUseFirestoreDataSource(): Boolean

    suspend fun fetchFlagsSnapshot(): FeatureFlagsSnapshot = FeatureFlagsSnapshot(
        useFirestore = fetchUseFirestoreDataSource(),
        appCheckEnabled = RemoteConfigDefaults.DEFAULT_APP_CHECK_ENABLED,
        fetchSucceeded = true,
    )
}

class FirebaseFeatureFlagsGateway(
    private val context: Context,
    private val operationTimeoutMs: Long = DEFAULT_RC_TIMEOUT_MS,
) : FeatureFlagsGateway {

    override suspend fun fetchUseFirestoreDataSource(): Boolean {
        return fetchFlagsSnapshot().useFirestore
    }

    override suspend fun fetchFlagsSnapshot(): FeatureFlagsSnapshot {
        val fallbackFirestore = BuildConfig.USE_FIRESTORE_DATA_SOURCE
        val fallbackAppCheck = RemoteConfigDefaults.DEFAULT_APP_CHECK_ENABLED
        val fallbackPrivacy = LegalSupportConfig.sanitizeLegalUrl(BuildConfig.PRIVACY_POLICY_URL)
        val fallbackTerms = LegalSupportConfig.sanitizeLegalUrl(BuildConfig.TERMS_URL)
        val fallbackSupport = LegalSupportConfig.sanitizeSupportEmail(BuildConfig.SUPPORT_EMAIL)
        val fallbackBusConfig = ParentBusConfig()
        val hasFirebase = runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)
        if (!hasFirebase) {
            BusConfigRegistry.replace(fallbackBusConfig)
            return FeatureFlagsSnapshot(
                useFirestore = resolveUseFirestoreFromRemoteConfig(
                    buildConfigDefault = fallbackFirestore,
                    hasFirebaseApp = false,
                    fetchSucceeded = false,
                    activatedValue = null,
                    isActivatedValueFromRemote = false,
                ),
                appCheckEnabled = fallbackAppCheck,
                privacyPolicyUrl = fallbackPrivacy,
                termsUrl = fallbackTerms,
                supportEmail = fallbackSupport,
                busConfig = fallbackBusConfig,
                fetchSucceeded = false,
                errorMessage = "firebase_app_missing",
                firebaseAppMissing = true,
            )
        }

        return runCatching {
            val remoteConfig = FirebaseRemoteConfig.getInstance()
            val settings = FirebaseRemoteConfigSettings.Builder()
                .setMinimumFetchIntervalInSeconds(AdsConfig.MIN_FETCH_INTERVAL_SECONDS)
                .build()
            withTimeoutOrNull(operationTimeoutMs) {
                remoteConfig.setConfigSettingsAsync(settings).awaitResultOrThrow()
                remoteConfig.setDefaultsAsync(RemoteConfigDefaults.allDefaults()).awaitResultOrThrow()
                remoteConfig.fetchAndActivate().awaitResultOrThrow()
            } ?: throw IllegalStateException("remote_config_timeout")

            val rcFirestoreValue = remoteConfig.getValue(RemoteConfigDefaults.KEY_USE_FIRESTORE_DATA_SOURCE)
            val resolvedFirestore = resolveUseFirestoreFromRemoteConfig(
                buildConfigDefault = fallbackFirestore,
                hasFirebaseApp = true,
                fetchSucceeded = true,
                activatedValue = rcFirestoreValue.asBoolean(),
                isActivatedValueFromRemote = rcFirestoreValue.source == FirebaseRemoteConfig.VALUE_SOURCE_REMOTE,
            )
            val remoteAppCheck = remoteConfig.getBoolean(RemoteConfigDefaults.KEY_APP_CHECK_ENABLED)
            val remotePrivacy = LegalSupportConfig.sanitizeLegalUrl(
                remoteConfig.getString(RemoteConfigDefaults.KEY_PRIVACY_POLICY_URL),
            ).ifBlank { fallbackPrivacy }
            val remoteTerms = LegalSupportConfig.sanitizeLegalUrl(
                remoteConfig.getString(RemoteConfigDefaults.KEY_TERMS_URL),
            ).ifBlank { fallbackTerms }
            val remoteSupport = LegalSupportConfig.sanitizeSupportEmail(
                remoteConfig.getString(RemoteConfigDefaults.KEY_SUPPORT_EMAIL),
            ).ifBlank { fallbackSupport }
            val remoteBusConfig = ParentBusConfig.fromRemoteConfig(remoteConfig)
            BusConfigRegistry.replace(remoteBusConfig)

            FeatureFlagsSnapshot(
                useFirestore = resolvedFirestore,
                appCheckEnabled = remoteAppCheck,
                privacyPolicyUrl = remotePrivacy,
                termsUrl = remoteTerms,
                supportEmail = remoteSupport,
                busConfig = remoteBusConfig,
                fetchSucceeded = true,
            )
        }.getOrElse { err ->
            val cachedRemoteFirestore = runCatching {
                val rc = FirebaseRemoteConfig.getInstance()
                val value = rc.getValue(RemoteConfigDefaults.KEY_USE_FIRESTORE_DATA_SOURCE)
                value.asBoolean() to (value.source == FirebaseRemoteConfig.VALUE_SOURCE_REMOTE)
            }.getOrNull()
            val resolvedFirestore = resolveUseFirestoreFromRemoteConfig(
                buildConfigDefault = fallbackFirestore,
                hasFirebaseApp = true,
                fetchSucceeded = false,
                activatedValue = cachedRemoteFirestore?.first,
                isActivatedValueFromRemote = cachedRemoteFirestore?.second == true,
            )
            BusConfigRegistry.replace(fallbackBusConfig)
            FeatureFlagsSnapshot(
                useFirestore = resolvedFirestore,
                appCheckEnabled = fallbackAppCheck,
                privacyPolicyUrl = fallbackPrivacy,
                termsUrl = fallbackTerms,
                supportEmail = fallbackSupport,
                busConfig = fallbackBusConfig,
                fetchSucceeded = false,
                errorMessage = err.localizedMessage ?: err::class.java.simpleName,
            )
        }
    }

    private suspend fun <T> Task<T>.awaitResultOrThrow(): T = suspendCancellableCoroutine { cont ->
        addOnCompleteListener { task ->
            if (!cont.isActive) return@addOnCompleteListener
            val ex = task.exception
            if (ex != null) {
                cont.resumeWith(Result.failure(ex))
            } else {
                @Suppress("UNCHECKED_CAST")
                cont.resume(task.result as T)
            }
        }
    }

    companion object {
        const val DEFAULT_RC_TIMEOUT_MS = 10_000L
    }
}
