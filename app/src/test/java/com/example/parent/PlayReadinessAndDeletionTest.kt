package com.example.parent

import android.content.Context
import com.example.parent.ads.AdsController
import com.example.parent.auth.AuthDeleteResult
import com.example.parent.auth.AuthGateway
import com.example.parent.auth.AuthUser
import com.example.parent.auth.SignInResult
import com.example.parent.data.AccountDeletionCoordinator
import com.example.parent.data.AccountDeletionErrorKind
import com.example.parent.data.AccountDeletionPhase
import com.example.parent.data.LegalSupportConfig
import com.example.parent.data.ParentPreferences
import com.example.parent.data.UnlinkWriteResult
import com.example.parent.model.AppLanguage
import com.example.parent.model.AttendanceStatus
import com.example.parent.model.AttendanceSummary
import com.example.parent.model.ChildEnrollmentStatus
import com.example.parent.model.ChildProfile
import com.example.parent.model.ChildSummary
import com.example.parent.model.FeesSummary
import com.example.parent.model.ThemeMode
import com.example.parent.model.UpcomingEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlayReadinessAndDeletionTest {

    private fun sampleChildSummary(id: String, docPath: String): ChildSummary = ChildSummary(
        child = ChildProfile(
            id = id,
            nameHi = "बच्चा $id",
            nameEn = "Child $id",
            className = "5",
            section = "A",
            rollNumber = "1",
            schoolLabelHi = "विद्यालय",
            schoolLabelEn = "School",
            documentPath = docPath,
            status = ChildEnrollmentStatus.ACTIVE,
        ),
        attendanceSummary = AttendanceSummary(
            childId = id,
            monthKey = "2026-12",
            monthLabelHi = "दिसंबर 2026",
            monthLabelEn = "December 2026",
            todayStatus = AttendanceStatus.PRESENT,
            presentCount = 10,
            absentCount = 0,
            leaveCount = 0,
            holidayCount = 0,
            percentage = 100,
            firstDayOffset = 0,
            days = emptyList(),
        ),
        feesSummary = FeesSummary(
            childId = id,
            pendingAmountInr = 0,
            paidTotalInr = 0,
            dueDateLabel = "",
            receipts = emptyList(),
        ),
        results = emptyList(),
        latestNotices = emptyList(),
        upcomingEvent = UpcomingEvent(
            titleHi = "सूचना",
            titleEn = "Notice",
            dateLabel = "",
            subtitleHi = "",
            subtitleEn = "",
        ),
    )

    private class RecordingPreferences : ParentPreferences {
        var clearedCount = 0
        override val languageFlow: Flow<AppLanguage> = MutableStateFlow(AppLanguage.HINDI)
        override val themeModeFlow: Flow<ThemeMode> = MutableStateFlow(ThemeMode.SYSTEM)
        override val selectedChildIdFlow: Flow<String?> = MutableStateFlow(null)
        override suspend fun setLanguage(language: AppLanguage) {}
        override suspend fun setThemeMode(mode: ThemeMode) {}
        override suspend fun setSelectedChildId(childId: String) {}
        override suspend fun clearAllPreferences() {
            clearedCount += 1
        }
    }

    private fun locateFile(rootRelative: String, appRelative: String): File {
        val candidates = listOf(File(rootRelative), File(appRelative))
        return candidates.firstOrNull { it.exists() } ?: candidates.first()
    }

    @Test
    fun `release ad unit resolver rejects test prefix when test ads are disallowed`() {
        val testBanner = "ca-app-pub-3940256099942544/6300978111"
        val prodBanner = "ca-app-pub-1111111111111111/2222222222"

        // Debug allows test fallback
        assertEquals(
            testBanner,
            AdsController.resolveAdUnitId(
                secretsValue = testBanner,
                releaseOverride = "",
                allowTestAdIds = true,
            ),
        )
        // Release prefers explicit override over .env.example test fallback
        assertEquals(
            prodBanner,
            AdsController.resolveAdUnitId(
                secretsValue = testBanner,
                releaseOverride = prodBanner,
                allowTestAdIds = false,
            ),
        )
        // Release refuses to expose test ID even if override is empty
        assertEquals(
            "",
            AdsController.resolveAdUnitId(
                secretsValue = testBanner,
                releaseOverride = "",
                allowTestAdIds = false,
            ),
        )
        assertTrue(BuildConfig.DEBUG == BuildConfig.ALLOW_TEST_AD_IDS)
        assertEquals(AdsController.defaultBannerAdUnitId(), AdsController().bannerAdUnitId)
    }

    @Test
    fun `release gradle configuration enforces non-debuggable minify and blocks test ad ids`() {
        val gradleFile = locateFile("app/build.gradle.kts", "build.gradle.kts")
        assertTrue(gradleFile.exists())
        val content = gradleFile.readText()
        assertTrue(content.contains("isDebuggable = false"))
        assertTrue(content.contains("isMinifyEnabled = true"))
        assertTrue(content.contains("isShrinkResources = true"))
        assertTrue(content.contains("buildConfigField(\"boolean\", \"ALLOW_TEST_AD_IDS\", \"false\")"))
        assertTrue(content.contains("buildConfigField(\"boolean\", \"ALLOW_TEST_AD_IDS\", \"true\")"))
        assertTrue(content.contains("ca-app-pub-3940256099942544"))
    }

    @Test
    fun `manifest allows only minimal permissions and disables cleartext and autobackup`() {
        val manifestFile = locateFile("app/src/main/AndroidManifest.xml", "src/main/AndroidManifest.xml")
        assertTrue(manifestFile.exists())
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(manifestFile)
        val permNodes = doc.getElementsByTagName("uses-permission")
        val permissions = (0 until permNodes.length).mapNotNull { idx ->
            permNodes.item(idx).attributes?.getNamedItem("android:name")?.nodeValue
        }.toSet()

        assertEquals(
            setOf(
                "android.permission.INTERNET",
                "android.permission.RECORD_AUDIO",
                "android.permission.ACCESS_NETWORK_STATE",
                "com.google.android.gms.permission.AD_ID",
            ),
            permissions,
        )

        val appAttrs = doc.getElementsByTagName("application").item(0).attributes
        assertEquals("false", appAttrs.getNamedItem("android:allowBackup")?.nodeValue)
        assertEquals("false", appAttrs.getNamedItem("android:usesCleartextTraffic")?.nodeValue)
        assertEquals(
            "@xml/network_security_config",
            appAttrs.getNamedItem("android:networkSecurityConfig")?.nodeValue,
        )

        val netConfig = locateFile(
            "app/src/main/res/xml/network_security_config.xml",
            "src/main/res/xml/network_security_config.xml",
        ).readText()
        assertTrue(netConfig.contains("cleartextTrafficPermitted=\"false\""))

        val backupRules = locateFile(
            "app/src/main/res/xml/backup_rules.xml",
            "src/main/res/xml/backup_rules.xml",
        ).readText()
        assertTrue(backupRules.contains("<exclude domain=\"sharedpref\" path=\".\""))
    }

    @Test
    fun `proguard rules keep dynamic App Check Play Integrity factory and Crashlytics`() {
        val proguard = locateFile("app/proguard-rules.pro", "proguard-rules.pro").readText()
        assertTrue(proguard.contains("com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory"))
        assertTrue(proguard.contains("getInstance"))
        assertTrue(proguard.contains("com.google.firebase.crashlytics.FirebaseCrashlytics"))
        assertTrue(proguard.contains("androidx.credentials.playservices.CredentialProviderPlayServicesImpl"))
    }

    @Test
    fun `legal support sanitizer only allows https URLs and valid emails`() {
        assertEquals("", LegalSupportConfig.sanitizeLegalUrl("http://example.com/privacy"))
        assertEquals("", LegalSupportConfig.sanitizeLegalUrl("javascript:alert(1)"))
        assertEquals(
            "https://example.org/privacy",
            LegalSupportConfig.sanitizeLegalUrl("  https://example.org/privacy  "),
        )
        assertEquals("", LegalSupportConfig.sanitizeSupportEmail("not an email"))
        assertEquals(
            "support@example.org",
            LegalSupportConfig.sanitizeSupportEmail(" support@example.org "),
        )
    }

    @Test
    fun `account deletion live success unlinks all distinct children then deletes auth and clears local data`() = runTest {
        val unlinked = mutableListOf<Pair<String, String>>()
        var authDeleteCalls = 0
        var signOutCalls = 0
        var unreadCleared = 0
        var pathCleared = 0
        val prefs = RecordingPreferences()

        val auth = object : AuthGateway {
            override fun isFirebaseConfigured() = true
            override fun resolveWebClientId() = "web-id"
            override fun currentSignedInUser() = AuthUser("u1", "Parent", "p@example.com", false)
            override suspend fun signInWithGoogle(activityContext: Context) = SignInResult.Cancelled
            override suspend fun signOut() {
                signOutCalls += 1
            }
            override suspend fun deleteCurrentUser(): AuthDeleteResult {
                authDeleteCalls += 1
                return AuthDeleteResult.Success
            }
        }

        val coordinator = AccountDeletionCoordinator(
            authGateway = auth,
            preferences = prefs,
            clearUnreadStore = { unreadCleared += 1 },
            clearSelectedChildPath = { pathCleared += 1 },
            unlinkChild = { path, uid ->
                unlinked.add(path to uid)
                UnlinkWriteResult.Success
            },
        )

        val children = listOf(
            sampleChildSummary("c1", "organisations/org1/childSummaries/c1"),
            sampleChildSummary("c1_dup", "organisations/org1/childSummaries/c1"),
            sampleChildSummary("c2", "organisations/org2/childSummaries/c2"),
            sampleChildSummary("c_blank", ""),
        )

        val result = coordinator.deleteAccount(
            uid = "u1",
            isDemoSession = false,
            isOnline = true,
            children = children,
            activityContext = null,
        )

        assertEquals(AccountDeletionPhase.SUCCESS, result.phase)
        assertEquals(2, result.unlinkedCount)
        assertFalse(result.completedDemoOnly)
        assertEquals(
            listOf(
                "organisations/org1/childSummaries/c1" to "u1",
                "organisations/org2/childSummaries/c2" to "u1",
            ),
            unlinked,
        )
        assertEquals(1, authDeleteCalls)
        assertEquals(1, unreadCleared)
        assertEquals(1, prefs.clearedCount)
        assertEquals(1, pathCleared)
        assertEquals(1, signOutCalls)
    }

    @Test
    fun `account deletion retries after recent login reauth`() = runTest {
        var authDeleteCalls = 0
        var reauthCalls = 0
        val prefs = RecordingPreferences()
        val auth = object : AuthGateway {
            override fun isFirebaseConfigured() = true
            override fun resolveWebClientId() = "web-id"
            override fun currentSignedInUser() = AuthUser("u1", "Parent", "p@example.com", false)
            override suspend fun signInWithGoogle(activityContext: Context) = SignInResult.Cancelled
            override suspend fun reauthenticateWithGoogle(activityContext: Context): SignInResult {
                reauthCalls += 1
                return SignInResult.Success(AuthUser("u1", "Parent", "p@example.com", false))
            }
            override suspend fun deleteCurrentUser(): AuthDeleteResult {
                authDeleteCalls += 1
                return if (authDeleteCalls == 1) {
                    AuthDeleteResult.RequiresRecentLogin
                } else {
                    AuthDeleteResult.Success
                }
            }
            override suspend fun signOut() {}
        }

        val coordinator = AccountDeletionCoordinator(
            authGateway = auth,
            preferences = prefs,
            clearUnreadStore = {},
            clearSelectedChildPath = {},
            unlinkChild = { _, _ -> UnlinkWriteResult.Success },
        )

        val result = coordinator.deleteAccount(
            uid = "u1",
            isDemoSession = false,
            isOnline = true,
            children = listOf(sampleChildSummary("c1", "organisations/org1/childSummaries/c1")),
            activityContext = RuntimeEnvironment.getApplication(),
        )

        assertEquals(AccountDeletionPhase.SUCCESS, result.phase)
        assertEquals(1, reauthCalls)
        assertEquals(2, authDeleteCalls)
        assertEquals(1, prefs.clearedCount)
    }

    @Test
    fun `account deletion stops before deleting auth when child unlink fails`() = runTest {
        var authDeleteCalls = 0
        var signOutCalls = 0
        val prefs = RecordingPreferences()
        val auth = object : AuthGateway {
            override fun isFirebaseConfigured() = true
            override fun resolveWebClientId() = "web-id"
            override fun currentSignedInUser() = AuthUser("u1", "Parent", "p@example.com", false)
            override suspend fun signInWithGoogle(activityContext: Context) = SignInResult.Cancelled
            override suspend fun deleteCurrentUser(): AuthDeleteResult {
                authDeleteCalls += 1
                return AuthDeleteResult.Success
            }
            override suspend fun signOut() {
                signOutCalls += 1
            }
        }

        val coordinator = AccountDeletionCoordinator(
            authGateway = auth,
            preferences = prefs,
            clearUnreadStore = {},
            clearSelectedChildPath = {},
            unlinkChild = { _, _ -> UnlinkWriteResult.PermissionDenied },
        )

        val result = coordinator.deleteAccount(
            uid = "u1",
            isDemoSession = false,
            isOnline = true,
            children = listOf(sampleChildSummary("c1", "organisations/org1/childSummaries/c1")),
            activityContext = null,
        )

        assertEquals(AccountDeletionPhase.ERROR, result.phase)
        assertEquals(AccountDeletionErrorKind.UNLINK_PERMISSION_DENIED, result.errorKind)
        assertEquals(0, authDeleteCalls)
        assertEquals(0, prefs.clearedCount)
        assertEquals(0, signOutCalls)
    }

    @Test
    fun `account deletion blocks cleanly when offline and handles demo session without auth calls`() = runTest {
        var unlinkCalls = 0
        var authDeleteCalls = 0
        var signOutCalls = 0
        val prefs = RecordingPreferences()

        val auth = object : AuthGateway {
            override fun isFirebaseConfigured() = true
            override fun resolveWebClientId() = "web-id"
            override fun currentSignedInUser() = null
            override suspend fun signInWithGoogle(activityContext: Context) = SignInResult.Cancelled
            override suspend fun deleteCurrentUser(): AuthDeleteResult {
                authDeleteCalls += 1
                return AuthDeleteResult.Success
            }
            override suspend fun signOut() {
                signOutCalls += 1
            }
        }

        val coordinator = AccountDeletionCoordinator(
            authGateway = auth,
            preferences = prefs,
            clearUnreadStore = {},
            clearSelectedChildPath = {},
            unlinkChild = { _, _ ->
                unlinkCalls += 1
                UnlinkWriteResult.Success
            },
        )

        val offlineResult = coordinator.deleteAccount(
            uid = "u1",
            isDemoSession = false,
            isOnline = false,
            children = listOf(sampleChildSummary("c1", "organisations/org1/childSummaries/c1")),
            activityContext = null,
        )
        assertEquals(AccountDeletionPhase.OFFLINE_BLOCKED, offlineResult.phase)
        assertEquals(0, unlinkCalls)
        assertEquals(0, authDeleteCalls)

        val demoResult = coordinator.deleteAccount(
            uid = "demo_parent",
            isDemoSession = true,
            isOnline = true,
            children = listOf(sampleChildSummary("c1", "organisations/org1/childSummaries/c1")),
            activityContext = null,
        )
        assertEquals(AccountDeletionPhase.SUCCESS, demoResult.phase)
        assertTrue(demoResult.completedDemoOnly)
        assertEquals(0, unlinkCalls)
        assertEquals(0, authDeleteCalls)
        assertEquals(1, prefs.clearedCount)
        assertEquals(1, signOutCalls)
    }
}
