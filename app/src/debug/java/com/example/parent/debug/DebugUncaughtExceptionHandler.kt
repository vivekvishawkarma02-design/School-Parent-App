package com.example.parent.debug

import android.content.Context

internal class DebugUncaughtExceptionHandler private constructor(
    private val appContext: Context,
    private val previousHandler: Thread.UncaughtExceptionHandler?,
) : Thread.UncaughtExceptionHandler {

    override fun uncaughtException(thread: Thread, throwable: Throwable) {
        runCatching {
            DebugCrashStore.writeCrashReport(
                context = appContext,
                throwable = throwable,
            )
        }
        runCatching {
            previousHandler?.uncaughtException(thread, throwable)
        }
    }

    companion object {
        private val installLock = Any()

        fun install(context: Context) {
            synchronized(installLock) {
                val current = Thread.getDefaultUncaughtExceptionHandler()
                if (current is DebugUncaughtExceptionHandler) return
                Thread.setDefaultUncaughtExceptionHandler(
                    DebugUncaughtExceptionHandler(
                        appContext = context.applicationContext ?: context,
                        previousHandler = current,
                    ),
                )
            }
        }
    }
}
