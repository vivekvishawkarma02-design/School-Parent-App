package com.example.parent.data

import android.util.Log
import com.example.parent.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Debug-only lightweight meter logging snapshot document counts every 30s to Logcat.
 * Never logs in release builds.
 */
class ParentReadMeter(
    private val isDebugBuild: Boolean = BuildConfig.DEBUG,
    private val intervalMs: Long = 30_000L,
) {
    @Volatile
    var lastSnapshotDocCount: Int = 0
        private set

    @Volatile
    var totalSnapshots: Int = 0
        private set

    @Volatile
    var activeListeners: Int = 0
        private set

    private var logJob: Job? = null

    fun onListenerAttached() {
        activeListeners += 1
    }

    fun onListenerDetached() {
        activeListeners = (activeListeners - 1).coerceAtLeast(0)
    }

    fun onSnapshotReceived(docCount: Int) {
        lastSnapshotDocCount = docCount
        totalSnapshots += 1
    }

    fun startPeriodicLogging(scope: CoroutineScope) {
        if (!isDebugBuild) return
        if (logJob?.isActive == true) return
        logJob = scope.launch {
            while (isActive) {
                delay(intervalMs)
                if (activeListeners > 0 || totalSnapshots > 0) {
                    runCatching {
                        Log.d(
                            TAG,
                            "snapshotDocs=$lastSnapshotDocCount totalSnapshots=$totalSnapshots activeListeners=$activeListeners",
                        )
                    }
                }
            }
        }
    }

    fun stopPeriodicLogging() {
        logJob?.cancel()
        logJob = null
    }

    companion object {
        const val TAG = "ParentReadMeter"
    }
}
