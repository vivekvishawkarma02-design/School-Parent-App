package com.example.parent.data

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings

/**
 * Provides the single configured [FirebaseFirestore] instance targeting the shared
 * named Parent/Main database (`ai-studio-android-cpirepor-c096c7ab-e70c-4a6e-a857-45480b7c6954`).
 */
object ParentFirestoreProvider {

    const val NAMED_DATABASE_ID = "ai-studio-android-cpirepor-c096c7ab-e70c-4a6e-a857-45480b7c6954"

    @Volatile
    private var cacheConfiguredForDbId: String? = null

    fun resolveDatabaseId(context: Context? = null): String {
        if (context != null) {
            val resId = runCatching {
                context.resources.getIdentifier(
                    "firestore_database_id",
                    "string",
                    context.packageName,
                )
            }.getOrDefault(0)
            if (resId != 0) {
                val value = runCatching { context.getString(resId) }.getOrNull()?.trim().orEmpty()
                if (value.isNotBlank()) return value
            }
        }
        return NAMED_DATABASE_ID
    }

    fun getFirestore(context: Context? = null): FirebaseFirestore {
        if (context != null && FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        val dbId = resolveDatabaseId(context)
        val db = runCatching {
            FirebaseFirestore.getInstance(dbId)
        }.getOrElse {
            FirebaseFirestore.getInstance(FirebaseApp.getInstance(), dbId)
        }
        if (cacheConfiguredForDbId != dbId) {
            synchronized(this) {
                if (cacheConfiguredForDbId != dbId) {
                    runCatching {
                        val settings = FirebaseFirestoreSettings.Builder()
                            .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                            .build()
                        db.firestoreSettings = settings
                    }
                    cacheConfiguredForDbId = dbId
                }
            }
        }
        return db
    }
}
