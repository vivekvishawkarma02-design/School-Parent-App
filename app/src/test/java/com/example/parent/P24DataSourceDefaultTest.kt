package com.example.parent

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.example.parent.data.DataErrorKind
import com.example.parent.data.FakeParentDataSource
import com.example.parent.data.FirebaseChildSummaryClient
import com.example.parent.data.FirestoreChildClient
import com.example.parent.data.FirestoreParentDataSource
import com.example.parent.data.ParentChildrenLoadState
import com.example.parent.data.SchoolCodeNormalizer
import com.example.parent.data.SnapshotEvent
import com.example.parent.data.SwitchableParentDataSource
import com.example.parent.data.resolveUseFirestoreFromRemoteConfig
import com.example.parent.diagnostics.MaskedErrorLogRegistry
import com.example.parent.model.DebugDataSourceOverride
import com.example.parent.ui.design.DesignDataErrorState
import com.example.parent.ui.state.resolveTargetUseFirestore
import com.example.parent.ui.theme.SchoolParentTheme
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Unit and Compose tests for P24:
 * - Release defaults to live Firestore (`USE_FIRESTORE_DATA_SOURCE = true`).
 * - Remote Config kill switch (`remote false`) and last activated cached value are honored.
 * - Missing FirebaseApp emits `DataErrorKind.NOT_CONFIGURED` (`E-CFG-01`) with clear setup-incomplete copy.
 * - Debug overrides and `isDemoUser` isolation remain intact.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class P24DataSourceDefaultTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `resolveUseFirestoreFromRemoteConfig honors kill switch, cached remote value, default, and missing firebase`() {
        // Release: BuildConfig default = true
        assertFalse(
            "Remote false must act as kill switch even when release default is true",
            resolveUseFirestoreFromRemoteConfig(
                buildConfigDefault = true,
                hasFirebaseApp = true,
                fetchSucceeded = true,
                activatedValue = false,
                isActivatedValueFromRemote = true,
            ),
        )
        assertTrue(
            resolveUseFirestoreFromRemoteConfig(
                buildConfigDefault = true,
                hasFirebaseApp = true,
                fetchSucceeded = true,
                activatedValue = true,
                isActivatedValueFromRemote = true,
            ),
        )
        assertFalse(
            "Fetch failure with previously activated remote false must preserve false",
            resolveUseFirestoreFromRemoteConfig(
                buildConfigDefault = true,
                hasFirebaseApp = true,
                fetchSucceeded = false,
                activatedValue = false,
                isActivatedValueFromRemote = true,
            ),
        )
        assertTrue(
            "Fetch failure with previously activated remote true must preserve true",
            resolveUseFirestoreFromRemoteConfig(
                buildConfigDefault = true,
                hasFirebaseApp = true,
                fetchSucceeded = false,
                activatedValue = true,
                isActivatedValueFromRemote = true,
            ),
        )
        assertTrue(
            "Fetch failure with no prior remote value must fall back to release BuildConfig default (true)",
            resolveUseFirestoreFromRemoteConfig(
                buildConfigDefault = true,
                hasFirebaseApp = true,
                fetchSucceeded = false,
                activatedValue = false,
                isActivatedValueFromRemote = false,
            ),
        )
        assertTrue(
            "Fetch failure with null activated value must fall back to release BuildConfig default (true)",
            resolveUseFirestoreFromRemoteConfig(
                buildConfigDefault = true,
                hasFirebaseApp = true,
                fetchSucceeded = false,
                activatedValue = null,
                isActivatedValueFromRemote = false,
            ),
        )
        assertTrue(
            "Missing FirebaseApp in release must stay on Firestore path (never drop to fake demo data)",
            resolveUseFirestoreFromRemoteConfig(
                buildConfigDefault = true,
                hasFirebaseApp = false,
                fetchSucceeded = false,
                activatedValue = false,
                isActivatedValueFromRemote = true,
            ),
        )

        // Debug: BuildConfig default = false
        assertFalse(
            resolveUseFirestoreFromRemoteConfig(
                buildConfigDefault = false,
                hasFirebaseApp = true,
                fetchSucceeded = false,
                activatedValue = null,
                isActivatedValueFromRemote = false,
            ),
        )
        assertTrue(
            resolveUseFirestoreFromRemoteConfig(
                buildConfigDefault = false,
                hasFirebaseApp = true,
                fetchSucceeded = true,
                activatedValue = true,
                isActivatedValueFromRemote = true,
            ),
        )
    }

    @Test
    fun `resolveTargetUseFirestore preserves kill switch, debug override, and strict demo isolation`() {
        val switchable = SwitchableParentDataSource(
            fakeDataSource = FakeParentDataSource(),
            firestoreDataSource = FirestoreParentDataSource(childClient = NoopMissingFirebaseClient()),
            initialUseFirestore = true,
        )

        // Release honors remote kill switch (false) and ignores debugOverride
        assertFalse(
            resolveTargetUseFirestore(
                dataSource = switchable,
                isDemoUser = false,
                isDebugBuild = false,
                remoteUseFirestoreFlag = false,
                debugOverride = DebugDataSourceOverride.FIRESTORE,
            ),
        )
        assertTrue(
            resolveTargetUseFirestore(
                dataSource = switchable,
                isDemoUser = false,
                isDebugBuild = false,
                remoteUseFirestoreFlag = true,
                debugOverride = DebugDataSourceOverride.FAKE,
            ),
        )

        // Debug override AUTO / FAKE / FIRESTORE
        assertFalse(
            resolveTargetUseFirestore(
                dataSource = switchable,
                isDemoUser = false,
                isDebugBuild = true,
                remoteUseFirestoreFlag = false,
                debugOverride = DebugDataSourceOverride.AUTO,
            ),
        )
        assertTrue(
            resolveTargetUseFirestore(
                dataSource = switchable,
                isDemoUser = false,
                isDebugBuild = true,
                remoteUseFirestoreFlag = true,
                debugOverride = DebugDataSourceOverride.AUTO,
            ),
        )
        assertFalse(
            resolveTargetUseFirestore(
                dataSource = switchable,
                isDemoUser = false,
                isDebugBuild = true,
                remoteUseFirestoreFlag = true,
                debugOverride = DebugDataSourceOverride.FAKE,
            ),
        )
        assertTrue(
            resolveTargetUseFirestore(
                dataSource = switchable,
                isDemoUser = false,
                isDebugBuild = true,
                remoteUseFirestoreFlag = false,
                debugOverride = DebugDataSourceOverride.FIRESTORE,
            ),
        )

        // Demo user NEVER receives live Firestore data regardless of flags/overrides
        assertFalse(
            resolveTargetUseFirestore(
                dataSource = switchable,
                isDemoUser = true,
                isDebugBuild = false,
                remoteUseFirestoreFlag = true,
                debugOverride = DebugDataSourceOverride.FIRESTORE,
            ),
        )
        assertFalse(
            resolveTargetUseFirestore(
                dataSource = switchable,
                isDemoUser = true,
                isDebugBuild = true,
                remoteUseFirestoreFlag = true,
                debugOverride = DebugDataSourceOverride.FIRESTORE,
            ),
        )
        assertEquals("DEMO01", SchoolCodeNormalizer.DEMO_SCHOOL_CODE)
        switchable.close()
    }

    @Test
    fun `missing FirebaseApp maps cleanly to DataErrorKind NOT_CONFIGURED and E-CFG-01`() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val client = FirebaseChildSummaryClient(
            context = null,
            firestoreProvider = {
                throw IllegalStateException("Default FirebaseApp is not initialized in this process")
            },
        )
        val failure = client.fetchChildrenFromServer("uid_real")
        assertTrue(failure is SnapshotEvent.Failure && failure.isNotConfigured)

        val ds = FirestoreParentDataSource(
            childClient = NoopMissingFirebaseClient(),
            detachDelayMs = 0L,
            isDebugBuild = false,
            scope = TestScope(dispatcher),
        )
        ds.observeChildren("uid_real")
        advanceUntilIdle()
        val state = ds.observeChildren("uid_real").first { it !is ParentChildrenLoadState.Loading }
        assertEquals(ParentChildrenLoadState.Error(DataErrorKind.NOT_CONFIGURED), state)
        assertEquals("E-CFG-01", MaskedErrorLogRegistry.dataErrorCode(DataErrorKind.NOT_CONFIGURED))
        ds.close()
    }

    @Test
    fun `NOT_CONFIGURED error card displays clear setup-incomplete copy in Hindi and demo badge is localized`() {
        val baseCtx = ApplicationProvider.getApplicationContext<Context>()
        val hiConfig = android.content.res.Configuration(baseCtx.resources.configuration).apply {
            setLocale(java.util.Locale.forLanguageTag("hi"))
        }
        val enConfig = android.content.res.Configuration(baseCtx.resources.configuration).apply {
            setLocale(java.util.Locale.forLanguageTag("en"))
        }
        val hiCtx = baseCtx.createConfigurationContext(hiConfig)
        val enCtx = baseCtx.createConfigurationContext(enConfig)

        val expectedHindiTitle = hiCtx.getString(R.string.error_not_configured_title)
        val expectedHindiBody = hiCtx.getString(R.string.error_not_configured_body)
        assertEquals("डेमो डेटा", hiCtx.getString(R.string.demo_badge))
        assertEquals("Demo data", enCtx.getString(R.string.demo_badge))

        composeRule.setContent {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalContext provides hiCtx,
                androidx.compose.ui.platform.LocalConfiguration provides hiConfig,
            ) {
                SchoolParentTheme(darkTheme = false, isHindi = true, reduceMotion = true) {
                    DesignDataErrorState(
                        onRetry = {},
                        cardTestTag = "p24_not_configured_card",
                        retryTestTag = "p24_not_configured_retry",
                        errorKind = DataErrorKind.NOT_CONFIGURED,
                    )
                }
            }
        }
        composeRule.onNodeWithText(expectedHindiTitle).assertIsDisplayed()
        composeRule.onNodeWithText(expectedHindiBody).assertIsDisplayed()
    }

    private class NoopMissingFirebaseClient : FirestoreChildClient {
        override suspend fun fetchChildrenFromCache(guardianUid: String): SnapshotEvent =
            SnapshotEvent.Failure(isPermissionDenied = false, isNotConfigured = true, message = "firebase_app_missing")

        override suspend fun fetchChildrenFromServer(guardianUid: String): SnapshotEvent =
            SnapshotEvent.Failure(isPermissionDenied = false, isNotConfigured = true, message = "firebase_app_missing")

        override fun attachChildDocumentListener(
            documentPath: String,
            onEvent: (SnapshotEvent) -> Unit,
        ): () -> Unit = {}
    }
}
