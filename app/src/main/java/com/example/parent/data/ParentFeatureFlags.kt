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

/**
 * Shared Firebase Remote Config defaults so AdMob and data-source feature flags never overwrite
 * each other's in-app default values when calling `setDefaultsAsync`.
 */
object RemoteConfigDefaults {
    const val KEY_USE_FIRESTORE_DATA_SOURCE = "use_firestore_data_source"
    const val DEFAULT_USE_FIRESTORE_DATA_SOURCE = false

    fun allDefaults(): Map<String, Any> = buildMap {
        putAll(AdsConfig.defaultMap())
        put(KEY_USE_FIRESTORE_DATA_SOURCE, DEFAULT_USE_FIRESTORE_DATA_SOURCE)
    }
}

interface FeatureFlagsGateway {
    suspend fun fetchUseFirestoreDataSource(): Boolean
}

class FirebaseFeatureFlagsGateway(
    private val context: Context,
) : FeatureFlagsGateway {

    override suspend fun fetchUseFirestoreDataSource(): Boolean {
        val fallback = BuildConfig.USE_FIRESTORE_DATA_SOURCE
        val hasFirebase = runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)
        if (!hasFirebase) {
            return fallback
        }

        return runCatching {
            val remoteConfig = FirebaseRemoteConfig.getInstance()
            val settings = FirebaseRemoteConfigSettings.Builder()
                .setMinimumFetchIntervalInSeconds(AdsConfig.MIN_FETCH_INTERVAL_SECONDS)
                .build()
            remoteConfig.setConfigSettingsAsync(settings).awaitCompletion()
            remoteConfig.setDefaultsAsync(RemoteConfigDefaults.allDefaults()).awaitCompletion()
            remoteConfig.fetchAndActivate().awaitCompletion()
            val remoteEnabled = remoteConfig.getBoolean(RemoteConfigDefaults.KEY_USE_FIRESTORE_DATA_SOURCE)
            fallback || remoteEnabled
        }.getOrDefault(fallback)
    }

    private suspend fun <T> Task<T>.awaitCompletion(): T? = suspendCancellableCoroutine { cont ->
        addOnCompleteListener { task ->
            if (!cont.isActive) return@addOnCompleteListener
            if (task.isSuccessful) {
                cont.resume(task.result)
            } else {
                cont.resume(null)
            }
        }
    }
}
