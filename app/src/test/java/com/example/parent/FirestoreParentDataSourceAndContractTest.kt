package com.example.parent

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.example.parent.ads.AdsController
import com.example.parent.auth.AuthGateway
import com.example.parent.auth.AuthUser
import com.example.parent.auth.SignInResult
import com.example.parent.data.DataErrorKind
import com.example.parent.data.DataSourceProvider
import com.example.parent.data.FakeParentDataSource
import com.example.parent.data.FirestoreChildClient
import com.example.parent.data.FirestoreParentDataSource
import com.example.parent.data.SnapshotDocument
import com.example.parent.data.SnapshotEvent
import com.example.parent.model.ChildEnrollmentStatus
import com.example.parent.model.ChildSummary
import com.example.parent.network.ConnectivityMonitor
import com.example.parent.ui.screens.HomeScreen
import com.example.parent.ui.state.MainTab
import com.example.parent.ui.state.ParentAppViewModel
import com.example.parent.ui.state.ScreenDataState
import com.example.parent.ui.theme.SchoolParentTheme
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FirestoreParentDataSourceAndContractTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var app: Application

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        app = ApplicationProvider.getApplicationContext()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeChildClient : FirestoreChildClient {
        var cacheFetchCalls = 0
        var serverFetchCalls = 0
        var attachCount = 0
        var detachCount = 0
        var lastAttachedPath: String? = null
        var nextCacheEvent: SnapshotEvent = SnapshotEvent.Documents(emptyList(), isFromCache = true)
        var nextServerEvent: SnapshotEvent = SnapshotEvent.Documents(emptyList(), isFromCache = false)
        private val callbacks = linkedMapOf<String, (SnapshotEvent) -> Unit>()

        override suspend fun fetchChildrenFromCache(guardianUid: String): SnapshotEvent {
            cacheFetchCalls += 1
            return nextCacheEvent
        }

        override suspend fun fetchChildrenFromServer(guardianUid: String): SnapshotEvent {
            serverFetchCalls += 1
            return nextServerEvent
        }

        override fun attachChildDocumentListener(
            documentPath: String,
            onEvent: (SnapshotEvent) -> Unit,
        ): () -> Unit {
            attachCount += 1
            lastAttachedPath = documentPath
            callbacks[documentPath] = onEvent
            return {
                detachCount += 1
                callbacks.remove(documentPath)
            }
        }

        fun emitSnapshot(documentPath: String, event: SnapshotEvent) {
            callbacks[documentPath]?.invoke(event)
        }
    }

    private class StubConnectivity : ConnectivityMonitor {
        private val state = MutableStateFlow(true)
        override val isOnline: StateFlow<Boolean> = state
        override fun refreshStatus(): Boolean = true
        override fun start() {}
        override fun stop() {}
    }

    private class SignedInAuth : AuthGateway {
        private val user = AuthUser("uid_guard_1", "Parent", "parent@example.com", isDemoMode = false)
        override fun isFirebaseConfigured(): Boolean = true
        override fun resolveWebClientId(): String = "web-client"
        override fun currentSignedInUser(): AuthUser = user
        override suspend fun signInWithGoogle(activityContext: Context): SignInResult = SignInResult.Success(user)
        override suspend fun signOut() {}
    }

    private fun sampleDoc(
        id: String = "child_live_1",
        childName: String = "Kabir",
        schemaVersion: Int = 1,
        status: String = "ACTIVE",
    ): SnapshotDocument {
        return SnapshotDocument(
            id = id,
            path = "organisations/org_live/childSummaries/$id",
            data = mapOf(
                "schemaVersion" to schemaVersion,
                "orgId" to "org_live",
                "childKey" to id,
                "schoolDisplayName" to "Sample Academy",
                "status" to status,
                "leftDateMs" to 1791158400000L,
                "child" to mapOf(
                    "name" to childName,
                    "className" to "5",
                    "section" to "A",
                    "rollNo" to "11",
                ),
                "attendance" to mapOf(
                    "percent" to 90,
                    "months" to mapOf("2026-12" to "PPPPA"),
                ),
                "fees" to mapOf("totalDue" to 1500),
            ),
        )
    }

    @Test
    fun `firestore datasource maps cache-first data empty permission denied error and app update`() = runTest {
        val client = FakeChildClient()
        val cacheDoc = sampleDoc(id = "c1", childName = "Cached Riya")
        val serverDoc = sampleDoc(id = "c1", childName = "Server Riya")
        client.nextCacheEvent = SnapshotEvent.Documents(listOf(cacheDoc), isFromCache = true)
        client.nextServerEvent = SnapshotEvent.Documents(listOf(serverDoc), isFromCache = false)

        val ds = FirestoreParentDataSource(
            childClient = client,
            detachDelayMs = 200L,
            isDebugBuild = true,
            scope = TestScope(testDispatcher),
        )

        val vm = ParentAppViewModel(
            application = app,
            dataSource = ds,
            authGateway = SignedInAuth(),
            connectivityMonitor = StubConnectivity(),
            preferences = null,
            adsController = AdsController(timeProvider = { 1_000L }),
            interstitialHost = null,
            splashDelayMs = 0L,
            isDebugBuild = true,
        ).also { it.adsController.stopBannerRefreshLoop() }

        advanceUntilIdle()
        assertEquals(1, client.cacheFetchCalls)
        assertEquals(1, client.serverFetchCalls)
        assertEquals(1, ds.readMeter.cacheFetchCount)
        assertEquals(1, ds.readMeter.serverFetchCount)
        assertEquals(1, vm.uiState.value.children.size)
        assertEquals("Server Riya", vm.uiState.value.children.first().child.nameEn)
        assertTrue(vm.uiState.value.childrenState is ScreenDataState.Content)

        // Offline failure preserves cached data cleanly with isFromCache = true
        client.nextServerEvent = SnapshotEvent.Failure(isPermissionDenied = false, isUnavailableOrOffline = true)
        vm.refreshData()
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.children.size)
        assertTrue(vm.uiState.value.isFromCache)

        // Emit empty list from server
        client.nextServerEvent = SnapshotEvent.Documents(emptyList(), isFromCache = false)
        vm.retryLoad()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.childrenState is ScreenDataState.Empty)

        // Emit PERMISSION_DENIED -> wipes cache and enters PERMISSION_DENIED Error
        client.nextCacheEvent = SnapshotEvent.Documents(emptyList(), isFromCache = true)
        client.nextServerEvent = SnapshotEvent.Failure(isPermissionDenied = true, message = "Permission denied")
        vm.retryLoad()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.childrenState is ScreenDataState.Error)
        assertEquals(DataErrorKind.PERMISSION_DENIED, vm.uiState.value.dataErrorKind)

        // Emit schemaVersion = 2
        client.nextServerEvent = SnapshotEvent.Documents(listOf(sampleDoc(childName = "Future", schemaVersion = 2)))
        vm.retryLoad()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.requiresAppUpdate)

        ds.close()
    }

    @Test
    fun `single selected child listener stays at one across tabs switches on child change and detaches on background`() = runTest {
        val client = FakeChildClient()
        val c1 = sampleDoc(id = "c1", childName = "Arjun")
        val c2 = sampleDoc(id = "c2", childName = "Meera")
        client.nextServerEvent = SnapshotEvent.Documents(listOf(c1, c2), isFromCache = false)

        val ds = FirestoreParentDataSource(
            childClient = client,
            detachDelayMs = 250L,
            isDebugBuild = true,
            scope = TestScope(testDispatcher),
        )

        val vm = ParentAppViewModel(
            application = app,
            dataSource = ds,
            authGateway = SignedInAuth(),
            connectivityMonitor = StubConnectivity(),
            preferences = null,
            adsController = AdsController(timeProvider = { 1_000L }),
            interstitialHost = null,
            splashDelayMs = 0L,
            isDebugBuild = true,
        ).also { it.adsController.stopBannerRefreshLoop() }

        advanceUntilIdle()

        // Switch across all 5 tabs: listener MUST stay attached once for child 1
        MainTab.entries.forEach { tab ->
            vm.selectTab(tab)
            runCurrent()
        }
        assertEquals(1, client.attachCount)
        assertEquals(0, client.detachCount)
        assertEquals(1, ds.readMeter.activeListeners)
        assertEquals(c1.path, client.lastAttachedPath)

        // Switching selected child detaches old path and attaches ONLY new path
        vm.selectChild(1)
        advanceUntilIdle()
        assertEquals(2, client.attachCount)
        assertEquals(1, client.detachCount)
        assertEquals(1, ds.readMeter.activeListeners)
        assertEquals(c2.path, client.lastAttachedPath)

        // Live snapshot update on selected child updates state
        client.emitSnapshot(c2.path, SnapshotEvent.Documents(listOf(sampleDoc(id = "c2", childName = "Meera Updated"))))
        advanceUntilIdle()
        assertEquals("Meera Updated", vm.uiState.value.selectedChild?.child?.nameEn)

        // Move to background -> wait past 250ms -> detaches
        vm.onAppForegroundChanged(false)
        advanceTimeBy(300L)
        runCurrent()
        assertEquals(2, client.detachCount)
        assertEquals(0, ds.readMeter.activeListeners)

        // Return to foreground -> reattaches once
        vm.onAppForegroundChanged(true)
        runCurrent()
        assertEquals(3, client.attachCount)
        assertEquals(1, ds.readMeter.activeListeners)

        ds.close()
    }

    @Test
    fun `USE_FIRESTORE_DATA_SOURCE defaults to false and release build always hardcodes false`() {
        assertFalse(BuildConfig.USE_FIRESTORE_DATA_SOURCE)
        assertTrue(DataSourceProvider.create() is FakeParentDataSource)
        assertTrue(DataSourceProvider.create(useFirestore = true) is FirestoreParentDataSource)

        val appGradleFile = locateProjectFile("app/build.gradle.kts", "build.gradle.kts")
        val content = appGradleFile.readText()
        assertTrue(
            "Release buildType must hardcode USE_FIRESTORE_DATA_SOURCE to false",
            content.contains("""buildConfigField("boolean", "USE_FIRESTORE_DATA_SOURCE", "false")"""),
        )
    }

    @Test
    fun `home shows link child empty state only in live firestore mode and enables submit button on valid code`() {
        var code by mutableStateOf("")
        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = true, reduceMotion = true) {
                HomeScreen(
                    children = emptyList(),
                    selectedChildIndex = 0,
                    isHindi = true,
                    onSelectChild = {},
                    onOpenAttendance = {},
                    onOpenFees = {},
                    onOpenNotices = {},
                    onOpenResults = {},
                    childrenState = ScreenDataState.Empty,
                    isDemoSession = false,
                    isUsingFirestore = true,
                    linkCodeInput = code,
                    onLinkCodeInputChange = { code = it },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("link_child_empty_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("link_child_code_input").assertIsDisplayed()
        composeRule.onNodeWithTag("link_child_submit_button").assertIsNotEnabled()

        composeRule.runOnUiThread { code = "org_live~AB34CD78" }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("link_child_submit_button").assertIsEnabled()
    }

    @Test
    fun `home renders app update required card LEFT child banner and permission denied error`() {
        val sample = runBlocking { FakeParentDataSource().children().take(1) }
        val leftSummary = sample.first().copy(
            child = sample.first().child.copy(
                isDemo = false,
                status = ChildEnrollmentStatus.LEFT,
                leftDateLabel = "05 Oct 2026",
            ),
        )

        var requiresUpdate by mutableStateOf(true)
        var state by mutableStateOf<ScreenDataState<List<ChildSummary>>>(
            ScreenDataState.Content(listOf(leftSummary)),
        )

        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                HomeScreen(
                    children = listOf(leftSummary),
                    selectedChildIndex = 0,
                    isHindi = false,
                    onSelectChild = {},
                    onOpenAttendance = {},
                    onOpenFees = {},
                    onOpenNotices = {},
                    onOpenResults = {},
                    childrenState = state,
                    isDemoSession = false,
                    isUsingFirestore = true,
                    requiresAppUpdate = requiresUpdate,
                    dataErrorKind = DataErrorKind.PERMISSION_DENIED,
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("app_update_required_card").assertIsDisplayed()

        // Switch off requiresUpdate -> LEFT child banner appears
        composeRule.runOnUiThread { requiresUpdate = false }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("child_left_banner").assertIsDisplayed()

        // Switch to PERMISSION_DENIED Error state
        composeRule.runOnUiThread { state = ScreenDataState.Error }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_error_state").assertIsDisplayed()
        composeRule.onNodeWithText("Account Not Linked • अकाउंट जुड़ा नहीं है").assertIsDisplayed()
    }

    @Test
    fun `architecture check only ParentLinkCodeRepository has scoped arrayUnion arrayRemove write and no rules files`() {
        val mainJavaDir = locateProjectFile("app/src/main/java", "src/main/java")
        val ktFiles = mainJavaDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        assertTrue(ktFiles.isNotEmpty())

        ktFiles.forEach { file ->
            val text = file.readText()
            assertFalse("${file.name} must not use runTransaction", text.contains("runTransaction"))
            assertFalse("${file.name} must not use SetOptions", text.contains("SetOptions"))
            assertFalse("${file.name} must not call .set(", text.contains(".set("))
            assertFalse("${file.name} must not call .delete(", text.contains(".delete("))
            assertFalse("${file.name} must not call db.add(", text.contains("db.add("))
            assertFalse("${file.name} must not use collectionGroup for parentLinkCodes", text.contains("collectionGroup(\"parentLinkCodes\")"))

            if (file.name == "ParentLinkCodeRepository.kt") {
                assertTrue(text.contains("FieldValue.arrayUnion(uid)"))
                assertTrue(text.contains("FieldValue.arrayRemove(uid)"))
                assertTrue(text.contains("FIELD_GUARDIAN_UIDS"))
                assertTrue(text.contains("FIELD_USES_LEFT"))
                assertTrue(text.contains("FIELD_LAST_LINK_CODE"))
                assertTrue(text.contains("db.batch()"))
            } else {
                assertFalse("${file.name} must not use WriteBatch", text.contains("WriteBatch"))
                assertFalse("${file.name} must not call .batch(", text.contains(".batch("))
                assertFalse("${file.name} must not use FieldValue", text.contains("FieldValue"))
                assertFalse("${file.name} must not call .update(", text.contains(".update("))
            }
        }

        val rootDir = locateProjectFile(".", "..")
        assertFalse(File(rootDir, "firestore.rules").exists())
        assertFalse(File(rootDir, "firebase.json").exists())
    }

    private fun locateProjectFile(rootRelative: String, appRelative: String): File {
        val candidates = listOf(File(rootRelative), File(appRelative))
        return candidates.firstOrNull { it.exists() } ?: candidates.first()
    }
}
