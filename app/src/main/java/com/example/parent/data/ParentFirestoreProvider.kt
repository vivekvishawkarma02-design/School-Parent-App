package com.example.parent.data

import android.content.Context
import android.content.SharedPreferences
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Lightweight registry of active Firestore snapshot-listener detach hooks so sign-out and
 * account deletion can tear down every listener (including bus live listeners) before
 * terminating Firestore.
 */
object ActiveFirestoreListenerRegistry {
    private val detachHooks = ConcurrentHashMap<Any, () -> Unit>()

    fun register(onDetach: () -> Unit): () -> Unit {
        val token = Any()
        detachHooks[token] = onDetach
        return { detachHooks.remove(token) }
    }

    fun detachAll() {
        val snapshot = detachHooks.values.toList()
        detachHooks.clear()
        for (hook in snapshot) {
            runCatching { hook.invoke() }
        }
    }

    fun activeCount(): Int = detachHooks.size
}

/**
 * Serialized, race-free lifecycle controller enforcing:
 * 1. Zero reads/listeners while a wipe is in progress.
 * 2. Strict wipe order: detach listeners -> terminate() -> clearPersistence() -> drop reference.
 * 3. Persistent retry flag when terminate() or clearPersistence() fails so the next cold launch
 *    retries before creating a configured instance.
 */
internal class FirestoreCacheLifecycleController<T : Any>(
    private val detachAllListeners: () -> Unit,
    private val isPendingFlagSet: () -> Boolean,
    private val setPendingFlag: (Boolean) -> Unit,
    private val createInstance: (dbId: String) -> T,
    private val configureSettings: (instance: T, dbId: String) -> Unit,
    private val terminateInstance: suspend (instance: T) -> Result<Unit>,
    private val clearPersistenceForInstance: suspend (instance: T) -> Result<Unit>,
    private val onWipeError: (Throwable) -> Unit = {},
) {
    private val stateLock = Any()
    private val wipeMutex = Mutex()

    @Volatile
    private var activeInstance: T? = null

    @Volatile
    private var configuredDbId: String? = null

    @Volatile
    private var wipeInProgress: Boolean = false

    @Volatile
    private var launchRetryBlocked: Boolean = false

    fun hasActiveInstance(): Boolean = synchronized(stateLock) { activeInstance != null }

    fun isWipeInProgress(): Boolean = wipeInProgress

    fun getOrCreate(dbId: String): T {
        synchronized(stateLock) {
            if (wipeInProgress) {
                throw IllegalStateException("firestore_cache_wipe_in_progress")
            }
            if (launchRetryBlocked) {
                throw IllegalStateException("firestore_cache_wipe_pending")
            }
            val current = activeInstance
            if (current != null && configuredDbId == dbId) {
                return current
            }
            val created = createInstance(dbId)
            runCatching { configureSettings(created, dbId) }
            activeInstance = created
            configuredDbId = dbId
            return created
        }
    }

    fun markLaunchRetryGateIfNeeded() {
        synchronized(stateLock) {
            if (isPendingFlagSet() && activeInstance == null) {
                launchRetryBlocked = true
            }
        }
    }

    suspend fun retryPendingWipeIfNeeded(dbId: String): Boolean {
        if (!isPendingFlagSet()) {
            synchronized(stateLock) { launchRetryBlocked = false }
            return true
        }
        return wipeAndReset(
            dbId = dbId,
            onlyIfActiveOrPending = true,
            extraDetach = {},
        )
    }

    suspend fun wipeAndReset(
        dbId: String,
        onlyIfActiveOrPending: Boolean = false,
        extraDetach: () -> Unit = {},
    ): Boolean = wipeMutex.withLock {
        val hadActive = hasActiveInstance()
        val hadPending = isPendingFlagSet()
        if (onlyIfActiveOrPending && !hadActive && !hadPending) {
            synchronized(stateLock) { launchRetryBlocked = false }
            return@withLock true
        }

        synchronized(stateLock) {
            wipeInProgress = true
        }
        runCatching { setPendingFlag(true) }

        var succeeded = false
        try {
            runCatching { extraDetach() }
            runCatching { detachAllListeners() }

            val target: T? = synchronized(stateLock) {
                val previous = activeInstance
                activeInstance = null
                configuredDbId = null
                previous
            } ?: runCatching { createInstance(dbId) }.getOrNull()

            if (target == null) {
                succeeded = false
                return@withLock false
            }

            val terminateResult = runCatching { terminateInstance(target) }
                .getOrElse { Result.failure(it) }
            if (terminateResult.isFailure) {
                terminateResult.exceptionOrNull()?.let { err -> runCatching { onWipeError(err) } }
                return@withLock false
            }

            val clearResult = runCatching { clearPersistenceForInstance(target) }
                .getOrElse { Result.failure(it) }
            if (clearResult.isFailure) {
                clearResult.exceptionOrNull()?.let { err -> runCatching { onWipeError(err) } }
                return@withLock false
            }

            runCatching { setPendingFlag(false) }
            succeeded = true
            return@withLock true
        } finally {
            synchronized(stateLock) {
                activeInstance = null
                configuredDbId = null
                wipeInProgress = false
                launchRetryBlocked = false
            }
            if (!succeeded) {
                runCatching { setPendingFlag(true) }
            }
        }
    }
}

/**
 * Provides the single configured [FirebaseFirestore] instance targeting the shared
 * named Parent/Main database (`ai-studio-android-cpirepor-c096c7ab-e70c-4a6e-a857-45480b7c6954`).
 */
object ParentFirestoreProvider {

    const val NAMED_DATABASE_ID = "ai-studio-android-cpirepor-c096c7ab-e70c-4a6e-a857-45480b7c6954"
    internal const val PREFS_CACHE_STATE = "parent_firestore_cache_state"
    internal const val KEY_PENDING_WIPE = "pending_persistence_wipe_v1"
    internal const val DEFAULT_WIPE_TIMEOUT_MS = 5_000L

    @Volatile
    private var appContextRef: Context? = null

    private fun cachePrefs(context: Context?): SharedPreferences? {
        val target = context?.applicationContext ?: appContextRef ?: return null
        return runCatching {
            target.getSharedPreferences(PREFS_CACHE_STATE, Context.MODE_PRIVATE)
        }.getOrNull()
    }

    private fun readPendingWipeFlag(context: Context? = null): Boolean {
        return runCatching {
            cachePrefs(context)?.getBoolean(KEY_PENDING_WIPE, false) ?: false
        }.getOrDefault(false)
    }

    private fun writePendingWipeFlag(pending: Boolean, context: Context? = null) {
        runCatching {
            cachePrefs(context)?.edit()?.putBoolean(KEY_PENDING_WIPE, pending)?.commit()
        }
    }

    private fun ensureFirebaseApp(context: Context?) {
        if (context != null) {
            appContextRef = context.applicationContext
            if (FirebaseApp.getApps(context).isEmpty()) {
                FirebaseApp.initializeApp(context)
            }
        }
    }

    private val lifecycleController = FirestoreCacheLifecycleController<FirebaseFirestore>(
        detachAllListeners = ActiveFirestoreListenerRegistry::detachAll,
        isPendingFlagSet = { readPendingWipeFlag() },
        setPendingFlag = { pending -> writePendingWipeFlag(pending) },
        createInstance = { dbId ->
            runCatching {
                FirebaseFirestore.getInstance(dbId)
            }.getOrElse {
                FirebaseFirestore.getInstance(FirebaseApp.getInstance(), dbId)
            }
        },
        configureSettings = { db, _ ->
            val settings = FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                .build()
            db.firestoreSettings = settings
        },
        terminateInstance = { db ->
            awaitTaskWithTimeout(db.terminate(), DEFAULT_WIPE_TIMEOUT_MS)
        },
        clearPersistenceForInstance = { db ->
            awaitTaskWithTimeout(db.clearPersistence(), DEFAULT_WIPE_TIMEOUT_MS)
        },
    )

    fun resolveDatabaseId(context: Context? = null): String {
        val target = context ?: appContextRef
        if (target != null) {
            val resId = runCatching {
                target.resources.getIdentifier(
                    "firestore_database_id",
                    "string",
                    target.packageName,
                )
            }.getOrDefault(0)
            if (resId != 0) {
                val value = runCatching { target.getString(resId) }.getOrNull()?.trim().orEmpty()
                if (value.isNotBlank()) return value
            }
        }
        return NAMED_DATABASE_ID
    }

    fun prepareOnAppStart(context: Context) {
        appContextRef = context.applicationContext
        lifecycleController.markLaunchRetryGateIfNeeded()
    }

    fun hasPendingPersistenceWipe(context: Context? = null): Boolean =
        readPendingWipeFlag(context)

    fun isWipeInProgress(): Boolean = lifecycleController.isWipeInProgress()

    fun getFirestore(context: Context? = null): FirebaseFirestore {
        ensureFirebaseApp(context)
        val dbId = resolveDatabaseId(context)
        return lifecycleController.getOrCreate(dbId)
    }

    fun pauseNetwork(context: Context? = null) {
        if (!lifecycleController.hasActiveInstance()) return
        val target = context?.applicationContext ?: appContextRef ?: return
        appContextRef = target
        runCatching {
            if (FirebaseApp.getApps(target).isNotEmpty()) {
                getFirestore(target).disableNetwork()
            }
        }
    }

    fun resumeNetwork(context: Context? = null) {
        if (!lifecycleController.hasActiveInstance()) return
        val target = context?.applicationContext ?: appContextRef ?: return
        appContextRef = target
        runCatching {
            if (FirebaseApp.getApps(target).isNotEmpty()) {
                getFirestore(target).enableNetwork()
            }
        }
    }

    suspend fun retryPendingWipeIfNeeded(context: Context? = null): Boolean {
        val target = context?.applicationContext ?: appContextRef
        if (target != null) {
            appContextRef = target
        }
        if (!readPendingWipeFlag(target)) {
            return lifecycleController.retryPendingWipeIfNeeded(resolveDatabaseId(target))
        }
        return withContext(Dispatchers.IO) {
            runCatching { ensureFirebaseApp(target) }
                .fold(
                    onSuccess = {
                        val hasApp = target == null ||
                            runCatching { FirebaseApp.getApps(target).isNotEmpty() }.getOrDefault(false)
                        if (!hasApp) return@withContext false
                        lifecycleController.retryPendingWipeIfNeeded(resolveDatabaseId(target))
                    },
                    onFailure = { false },
                )
        }
    }

    suspend fun wipeOfflineCacheAndReset(
        context: Context? = null,
        onlyIfActiveOrPending: Boolean = true,
        extraDetach: () -> Unit = {},
    ): Boolean {
        val target = context?.applicationContext ?: appContextRef
        if (target != null) {
            appContextRef = target
        }
        if (onlyIfActiveOrPending &&
            !lifecycleController.hasActiveInstance() &&
            !readPendingWipeFlag(target)
        ) {
            runCatching { extraDetach() }
            runCatching { ActiveFirestoreListenerRegistry.detachAll() }
            return true
        }
        return withContext(Dispatchers.IO) {
            val hasApp = target == null || runCatching {
                ensureFirebaseApp(target)
                FirebaseApp.getApps(target).isNotEmpty()
            }.getOrDefault(false)
            if (!hasApp) {
                runCatching { extraDetach() }
                runCatching { ActiveFirestoreListenerRegistry.detachAll() }
                writePendingWipeFlag(true, target)
                return@withContext false
            }
            lifecycleController.wipeAndReset(
                dbId = resolveDatabaseId(target),
                onlyIfActiveOrPending = onlyIfActiveOrPending,
                extraDetach = extraDetach,
            )
        }
    }

    private suspend fun awaitTaskWithTimeout(task: Task<Void>, timeoutMs: Long): Result<Unit> {
        val completed = withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine<Result<Unit>> { cont ->
                task.addOnCompleteListener { done ->
                    if (!cont.isActive) return@addOnCompleteListener
                    val ex = done.exception
                    if (ex != null) {
                        cont.resume(Result.failure(ex))
                    } else {
                        cont.resume(Result.success(Unit))
                    }
                }
            }
        }
        return completed ?: Result.failure(IllegalStateException("firestore_wipe_timeout"))
    }
}

