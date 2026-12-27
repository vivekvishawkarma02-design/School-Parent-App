package com.example.parent.diagnostics

import android.content.Context
import com.example.parent.ads.AdDiagnosticsRegistry
import com.example.parent.ads.AdDiagnosticsSnapshot
import com.example.parent.bus.BusDiagnosticsStore
import com.example.parent.data.DemoJoinedChildrenRegistry
import com.example.parent.data.NoticeUnreadStore
import com.example.parent.data.ParentReadMeter
import com.example.parent.data.SchoolLookupDiagnosticsStore
import com.example.parent.ui.theme.clearChildAvatarCache

/**
 * Single helper clearing all app-managed local diagnostic stores, unread markers, and in-memory
 * caches on sign-out and account deletion. Never throws.
 */
object LocalStateWiper {
    fun clearDiagnosticsAndCaches() {
        runCatching { MaskedErrorLogRegistry.clear() }
        runCatching { DemoJoinedChildrenRegistry.clear() }
        runCatching { LastSyncTracker.clear() }
        runCatching { BusDiagnosticsStore.reset() }
        runCatching { SchoolLookupDiagnosticsStore.reset() }
        runCatching { AdDiagnosticsRegistry.replace(AdDiagnosticsSnapshot()) }
        runCatching { clearChildAvatarCache() }
        runCatching { ParentReadMeter.shared.reset() }
    }

    fun clearAllSessionStores(context: Context) {
        clearDiagnosticsAndCaches()
        val appCtx = context.applicationContext
        runCatching { NoticeUnreadStore(appCtx).clearAll() }
        runCatching { com.example.parent.data.ParentSuiteLocalPrefs.clearAll(appCtx) }
    }

    suspend fun clearChildSessionStores(
        context: Context,
        uid: String?,
        childId: String,
        preferences: com.example.parent.data.ParentPreferences?,
        orgId: String = "",
        busKey: String = "",
    ) {
        runCatching { NoticeUnreadStore(context.applicationContext).clearChild(uid, childId) }
        preferences?.clearHomeworkTokensForChild(childId)
        val cleanOrg = orgId.trim()
        val cleanBus = busKey.trim()
        if (cleanOrg.isNotEmpty() && cleanBus.isNotEmpty()) {
            preferences?.clearCachedBusRoute(cleanOrg, cleanBus)
        }
    }
}
