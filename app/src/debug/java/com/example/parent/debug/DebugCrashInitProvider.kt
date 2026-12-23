package com.example.parent.debug

import android.app.Activity
import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Bundle

class DebugCrashInitProvider : ContentProvider() {

    override fun onCreate(): Boolean {
        runCatching {
            val ctx = context ?: return@runCatching
            DebugUncaughtExceptionHandler.install(ctx)
            val app = (ctx as? Application) ?: (ctx.applicationContext as? Application) ?: return@runCatching
            registerRecoveryCallbacks(app)
        }
        return true
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0

    companion object {
        @Volatile
        private var registeredAppRef: java.lang.ref.WeakReference<Application>? = null

        @Volatile
        internal var promptShownThisProcess: Boolean = false

        internal fun resetLaunchGateForTest() {
            promptShownThisProcess = false
        }

        private fun registerRecoveryCallbacks(app: Application) {
            if (registeredAppRef?.get() === app) return
            registeredAppRef = java.lang.ref.WeakReference(app)
            app.registerActivityLifecycleCallbacks(
                object : Application.ActivityLifecycleCallbacks {
                    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
                        if (activity is DebugCrashRecoveryActivity) {
                            promptShownThisProcess = true
                            return
                        }
                        if (promptShownThisProcess) return
                        runCatching {
                            if (DebugCrashStore.hasCrashReport(activity)) {
                                promptShownThisProcess = true
                                activity.startActivity(
                                    Intent(activity, DebugCrashRecoveryActivity::class.java),
                                )
                            }
                        }
                    }

                    override fun onActivityStarted(activity: Activity) = Unit
                    override fun onActivityResumed(activity: Activity) = Unit
                    override fun onActivityPaused(activity: Activity) = Unit
                    override fun onActivityStopped(activity: Activity) = Unit
                    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
                    override fun onActivityDestroyed(activity: Activity) = Unit
                },
            )
        }
    }
}
