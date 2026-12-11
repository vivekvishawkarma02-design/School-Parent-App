package com.example.parent.data

import android.content.Context
import com.example.parent.diagnostics.CrashReporter
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.FirebaseAppCheck

enum class AppCheckRuntimeStatus {
    OFF,
    ON,
    ERROR,
}

data class AppCheckStatusSnapshot(
    val status: AppCheckRuntimeStatus = AppCheckRuntimeStatus.OFF,
    val providerLabel: String = "DISABLED",
    val errorSummary: String? = null,
)

/**
 * Safe, non-crashing Firebase App Check initializer gated behind [RemoteConfigDefaults.KEY_APP_CHECK_ENABLED].
 *
 * Uses Play Integrity on release builds and Debug provider on debug builds via variant-scoped
 * dependencies so release builds never embed the debug App Check provider.
 */
object ParentAppCheckManager {

    private const val PROVIDER_CLASS_DEBUG =
        "com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory"
    private const val PROVIDER_CLASS_PLAY_INTEGRITY =
        "com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory"

    @Volatile
    private var snapshot: AppCheckStatusSnapshot = AppCheckStatusSnapshot()

    fun currentStatus(): AppCheckStatusSnapshot = snapshot

    internal fun resetForTest() {
        snapshot = AppCheckStatusSnapshot()
    }

    fun initializeIfEnabled(
        context: Context,
        enabled: Boolean,
        isDebugBuild: Boolean,
        crashReporter: CrashReporter? = null,
        installer: ((Context, Boolean) -> String)? = null,
    ): AppCheckStatusSnapshot {
        if (!enabled) {
            val off = AppCheckStatusSnapshot(
                status = AppCheckRuntimeStatus.OFF,
                providerLabel = "DISABLED",
                errorSummary = null,
            )
            snapshot = off
            return off
        }

        val resolved = runCatching {
            val providerName = if (installer != null) {
                installer(context, isDebugBuild)
            } else {
                installFirebaseProvider(context, isDebugBuild)
            }
            AppCheckStatusSnapshot(
                status = AppCheckRuntimeStatus.ON,
                providerLabel = providerName,
                errorSummary = null,
            )
        }.getOrElse { err ->
            crashReporter?.recordNonFatal(err, "app_check_init")
            val reason = err.localizedMessage?.trim()?.take(140)
                ?: err::class.java.simpleName
            AppCheckStatusSnapshot(
                status = AppCheckRuntimeStatus.ERROR,
                providerLabel = if (isDebugBuild) "DEBUG" else "PLAY_INTEGRITY",
                errorSummary = reason,
            )
        }
        snapshot = resolved
        return resolved
    }

    private fun installFirebaseProvider(context: Context, isDebugBuild: Boolean): String {
        val apps = FirebaseApp.getApps(context)
        val app = apps.firstOrNull()
            ?: FirebaseApp.initializeApp(context)
            ?: throw IllegalStateException("FirebaseApp unavailable for App Check")

        val factoryClassName = if (isDebugBuild) {
            PROVIDER_CLASS_DEBUG
        } else {
            PROVIDER_CLASS_PLAY_INTEGRITY
        }
        val factoryClass = Class.forName(factoryClassName)
        val getInstanceMethod = factoryClass.getMethod("getInstance")
        val factory = getInstanceMethod.invoke(null) as? AppCheckProviderFactory
            ?: throw IllegalStateException("Invalid AppCheckProviderFactory: $factoryClassName")

        val appCheck = FirebaseAppCheck.getInstance(app)
        appCheck.installAppCheckProviderFactory(factory)
        return if (isDebugBuild) "DEBUG" else "PLAY_INTEGRITY"
    }
}
