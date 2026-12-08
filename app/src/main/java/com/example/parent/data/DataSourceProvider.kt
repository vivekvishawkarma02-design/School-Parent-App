package com.example.parent.data

import android.content.Context
import com.example.parent.BuildConfig
import com.example.parent.diagnostics.CrashReporter

object DataSourceProvider {
    fun create(
        useFirestore: Boolean = BuildConfig.USE_FIRESTORE_DATA_SOURCE,
        context: Context? = null,
        crashReporter: CrashReporter? = null,
    ): ParentDataSource {
        return if (useFirestore) {
            FirestoreParentDataSource(
                childClient = FirebaseChildSummaryClient(context = context),
                crashReporter = crashReporter,
            )
        } else {
            FakeParentDataSource()
        }
    }

    fun createSwitchable(
        context: Context? = null,
        initialUseFirestore: Boolean = BuildConfig.USE_FIRESTORE_DATA_SOURCE,
        crashReporter: CrashReporter? = null,
    ): SwitchableParentDataSource {
        return SwitchableParentDataSource(
            fakeDataSource = FakeParentDataSource(),
            firestoreDataSource = FirestoreParentDataSource(
                childClient = FirebaseChildSummaryClient(context = context),
                crashReporter = crashReporter,
            ),
            initialUseFirestore = initialUseFirestore,
        )
    }
}
