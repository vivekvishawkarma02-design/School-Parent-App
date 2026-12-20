package com.example.parent.data

import android.util.Log
import com.example.parent.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Debug-only lightweight meter logging Firestore cache/server read, write, and listener counts
 * every 30s to Logcat. Never logs PII or runs in release builds.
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

    @Volatile
    var cacheFetchCount: Int = 0
        private set

    @Volatile
    var serverFetchCount: Int = 0
        private set

    @Volatile
    var cacheDocsRead: Int = 0
        private set

    @Volatile
    var serverDocsRead: Int = 0
        private set

    @Volatile
    var writeOpsCount: Int = 0
        private set

    @Volatile
    var busReads: Int = 0
        private set

    @Volatile
    var lookupReads: Int = 0
        private set

    @Volatile
    var linkCheckReads: Int = 0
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

    fun onCacheFetch(docCount: Int) {
        cacheFetchCount += 1
        cacheDocsRead += docCount.coerceAtLeast(0)
    }

    fun onServerFetch(docCount: Int) {
        serverFetchCount += 1
        serverDocsRead += docCount.coerceAtLeast(0)
    }

    fun onAuxiliaryServerRead(area: ReadSourceArea, docCount: Int = 1) {
        val safeCount = docCount.coerceAtLeast(0)
        serverFetchCount += 1
        serverDocsRead += safeCount
        when (area) {
            ReadSourceArea.BUS_LIVE,
            ReadSourceArea.BUS_STATUS,
            ReadSourceArea.BUS_ROUTE,
            -> busReads += 1
            ReadSourceArea.SCHOOL_LOOKUP -> lookupReads += 1
            ReadSourceArea.LINK_CHECK -> linkCheckReads += 1
            ReadSourceArea.CHILD_SUMMARIES -> Unit
        }
    }

    fun onWriteOp() {
        writeOpsCount += 1
    }

    fun startPeriodicLogging(scope: CoroutineScope) {
        if (!isDebugBuild) return
        val interceptorName = scope.coroutineContext[kotlin.coroutines.ContinuationInterceptor]?.javaClass?.name.orEmpty()
        if (interceptorName.contains("TestDispatcher", ignoreCase = true)) return
        if (logJob?.isActive == true) return
        logJob = scope.launch {
            while (isActive) {
                delay(intervalMs)
                if (activeListeners > 0 || totalSnapshots > 0 || serverFetchCount > 0 || writeOpsCount > 0) {
                    runCatching {
                        Log.d(
                            TAG,
                            "activeListeners=$activeListeners snapshotDocs=$lastSnapshotDocCount totalSnapshots=$totalSnapshots " +
                                "cacheFetches=$cacheFetchCount cacheDocs=$cacheDocsRead " +
                                "serverFetches=$serverFetchCount serverDocs=$serverDocsRead " +
                                "busReads=$busReads lookupReads=$lookupReads linkCheckReads=$linkCheckReads writes=$writeOpsCount",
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

    fun reset() {
        stopPeriodicLogging()
        lastSnapshotDocCount = 0
        totalSnapshots = 0
        activeListeners = 0
        cacheFetchCount = 0
        serverFetchCount = 0
        cacheDocsRead = 0
        serverDocsRead = 0
        writeOpsCount = 0
        busReads = 0
        lookupReads = 0
        linkCheckReads = 0
    }

    enum class ReadSourceArea {
        CHILD_SUMMARIES,
        BUS_LIVE,
        BUS_STATUS,
        BUS_ROUTE,
        SCHOOL_LOOKUP,
        LINK_CHECK,
    }

    companion object {
        const val TAG = "ParentReadMeter"
        val shared: ParentReadMeter = ParentReadMeter()
    }
}

