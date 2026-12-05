package com.example.parent.data

import com.example.parent.BuildConfig

object DataSourceProvider {
    fun create(useFirestore: Boolean = BuildConfig.USE_FIRESTORE_DATA_SOURCE): ParentDataSource {
        return if (useFirestore) {
            FirestoreParentDataSource()
        } else {
            FakeParentDataSource()
        }
    }
}
