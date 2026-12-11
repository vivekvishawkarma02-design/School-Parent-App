package com.example.parent.data

import android.content.Context
import com.example.parent.BuildConfig
import com.example.parent.ads.AdsConfig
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
    const val DEFAULT_USE_FIRESTORE_DATA_SOURCE = false
    const val KEY_APP_CHECK_ENABLED = "app_check_enabled"
    val DEFAULT_APP_CHECK_ENABLED: Boolean
        get() = BuildConfig.APP_CHECK_ENABLED_DEFAULT

    fun allDefaults(): Map<String, Any> = buildMap {
        putAll(AdsConfig.defaultMap())
        put(KEY_USE_FIRESTORE_DATA_SOURCE, DEFAULT_USE_FIRESTORE_DATA_SOURCE)
        put(KEY_APP_CHECK_ENABLED, DEFAULT_APP_CHECK_ENABLED)
    }
}

data class FeatureFlagsSnapshot(
    val useFirestore: Boolean,
    val appCheckEnabled: Boolean,
    val fetchSucceeded: Boolean = true,
    val errorMessage: String? = null,
)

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
        val hasFirebase = runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)
        if (!hasFirebase) {
            return FeatureFlagsSnapshot(
                useFirestore = fallbackFirestore,
                appCheckEnabled = fallbackAppCheck,
                fetchSucceeded = true,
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

            val remoteFirestore = remoteConfig.getBoolean(RemoteConfigDefaults.KEY_USE_FIRESTORE_DATA_SOURCE)
            val remoteAppCheck = remoteConfig.getBoolean(RemoteConfigDefaults.KEY_APP_CHECK_ENABLED)
            FeatureFlagsSnapshot(
                useFirestore = fallbackFirestore || remoteFirestore,
                appCheckEnabled = remoteAppCheck,
                fetchSucceeded = true,
            )
        }.getOrElse { err ->
            FeatureFlagsSnapshot(
                useFirestore = fallbackFirestore,
                appCheckEnabled = fallbackAppCheck,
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
