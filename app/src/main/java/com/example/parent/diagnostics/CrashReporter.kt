package com.example.parent.diagnostics

import com.example.parent.BuildConfig
import com.google.firebase.crashlytics.FirebaseCrashlytics

interface CrashReporter {
    fun setCollectionEnabled(enabled: Boolean)
    fun isCollectionEnabled(): Boolean
    fun setCustomKey(key: CrashCustomKey, value: String)
    fun logBreadcrumb(message: String)
    fun recordNonFatal(throwable: Throwable, area: String)
    fun triggerDebugTestCrash(isDebugBuild: Boolean = BuildConfig.DEBUG)
}

/**
 * Sole production wrapper referencing [FirebaseCrashlytics].
 * Collection defaults OFF in debug builds and stays disabled in debug builds;
 * in release builds collection follows user preference (default ON) and disables immediately on toggle OFF.
 */
class FirebaseCrashReporter(
    private val isDebugBuild: Boolean = BuildConfig.DEBUG,
    private val crashlyticsProvider: () -> FirebaseCrashlytics? = {
        runCatching { FirebaseCrashlytics.getInstance() }.getOrNull()
    },
    private val localRecorder: (Throwable, String) -> Unit = { throwable, area ->
        MaskedErrorLogRegistry.recordException(throwable, area)
    },
) : CrashReporter {

    @Volatile
    private var collectionEnabled: Boolean = if (isDebugBuild) {
        false
    } else {
        BuildConfig.CRASHLYTICS_ENABLED_BY_DEFAULT
    }

    init {
        crashlyticsProvider()?.setCrashlyticsCollectionEnabled(collectionEnabled)
    }

    override fun setCollectionEnabled(enabled: Boolean) {
        val effective = if (isDebugBuild) false else enabled
        collectionEnabled = effective
        crashlyticsProvider()?.setCrashlyticsCollectionEnabled(effective)
    }

    override fun isCollectionEnabled(): Boolean = collectionEnabled

    override fun setCustomKey(key: CrashCustomKey, value: String) {
        val safeValue = CrashLogScrubber.sanitizeKeyValue(key, value)
        crashlyticsProvider()?.setCustomKey(key.keyName, safeValue)
    }

    override fun logBreadcrumb(message: String) {
        if (!collectionEnabled) return
        val scrubbed = CrashLogScrubber.scrub(message)
        if (scrubbed.isNotEmpty()) {
            crashlyticsProvider()?.log(scrubbed)
        }
    }

    override fun recordNonFatal(throwable: Throwable, area: String) {
        runCatching { localRecorder(throwable, area) }
        if (!collectionEnabled) return
        val sanitized = CrashLogScrubber.sanitizeException(throwable, area)
        crashlyticsProvider()?.recordException(sanitized)
    }

    override fun triggerDebugTestCrash(isDebugBuild: Boolean) {
        if (!isDebugBuild) return
        throw RuntimeException("Debug test crash triggered from Developer Options")
    }
}
