package com.example.parent

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.parent.data.ChildJoinTokenResolver
import com.example.parent.data.ChildSummaryMapper
import com.example.parent.data.ConfirmedSchool
import com.example.parent.data.DemoJoinedChildrenRegistry
import com.example.parent.data.FakeParentDataSource
import com.example.parent.data.LinkChildOutcome
import com.example.parent.data.LinkCodeLookupResult
import com.example.parent.data.LinkCodeRecord
import com.example.parent.data.LinkErrorCode
import com.example.parent.data.LinkFlowErrorMapper
import com.example.parent.data.LinkSummaryPreview
import com.example.parent.data.OrgCodeDocumentParser
import com.example.parent.data.ParentChildrenLoadState
import com.example.parent.data.ParentLinkCodeClient
import com.example.parent.data.ParentPreferences
import com.example.parent.data.ResolvedChildJoinToken
import com.example.parent.data.SchoolCodeNormalizer
import com.example.parent.data.SchoolLookupClient
import com.example.parent.data.SchoolLookupDiagnosticSnapshot
import com.example.parent.data.SchoolLookupDiagnosticsStore
import com.example.parent.data.SchoolLookupResult
import com.example.parent.data.SchoolOrgRecord
import com.example.parent.data.SelfLinkWriteResult
import com.example.parent.data.UnlinkWriteResult
import com.example.parent.diagnostics.LinkCheckReport
import com.example.parent.model.AppLanguage
import com.example.parent.model.AttendanceStatus
import com.example.parent.model.AttendanceSummary
import com.example.parent.model.ChildEnrollmentStatus
import com.example.parent.model.ChildProfile
import com.example.parent.model.ChildSummary
import com.example.parent.model.FeesSummary
import com.example.parent.model.ThemeMode
import com.example.parent.model.UpcomingEvent
import com.example.parent.ui.screens.LinkCheckScreen
import com.example.parent.ui.screens.SchoolConfirmationDialog
import com.example.parent.ui.screens.TwoStepAddChildCard
import com.example.parent.ui.state.AddChildFlowUiState
import com.example.parent.ui.state.AddChildFlowViewModel
import com.example.parent.ui.state.AddChildStep
import com.example.parent.ui.theme.SchoolParentTheme
import java.io.File
import java.util.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
class TwoStepAddChildFlowTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var app: Application

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        app = ApplicationProvider.getApplicationContext()
        DemoJoinedChildrenRegistry.clear()
        SchoolLookupDiagnosticsStore.reset()
    }

    @After
    fun tearDown() {
        DemoJoinedChildrenRegistry.clear()
        SchoolLookupDiagnosticsStore.reset()
        Dispatchers.resetMain()
    }

    private class FakePreferences(
        initialSchool: ConfirmedSchool? = null,
    ) : ParentPreferences {
        private val confirmedSchoolState = MutableStateFlow(initialSchool)
        private val wrongAttemptsState = MutableStateFlow(0)
        private val cooldownUntilState = MutableStateFlow(0L)
        private val selectedChildState = MutableStateFlow<String?>(null)

        override val languageFlow: Flow<AppLanguage> = MutableStateFlow(AppLanguage.ENGLISH)
        override val themeModeFlow: Flow<ThemeMode> = MutableStateFlow(ThemeMode.SYSTEM)
        override val selectedChildIdFlow: Flow<String?> = selectedChildState
        override val linkWrongAttemptsFlow: Flow<Int> = wrongAttemptsState
        override val linkCooldownUntilMsFlow: Flow<Long> = cooldownUntilState
        override val confirmedSchoolFlow: Flow<ConfirmedSchool?> = confirmedSchoolState

        override suspend fun setLanguage(language: AppLanguage) {}
        override suspend fun setThemeMode(mode: ThemeMode) {}
        override suspend fun setSelectedChildId(childId: String) {
            selectedChildState.value = childId
        }

        override suspend fun setLinkWrongAttempts(attempts: Int) {
            wrongAttemptsState.value = attempts
        }

        override suspend fun setLinkCooldownUntilMs(untilMs: Long) {
            cooldownUntilState.value = untilMs
        }

        override suspend fun setConfirmedSchool(school: ConfirmedSchool) {
            confirmedSchoolState.value = school
        }

        override suspend fun clearConfirmedSchool() {
            confirmedSchoolState.value = null
        }

        fun currentConfirmedSchool(): ConfirmedSchool? = confirmedSchoolState.value
    }

    private class RecordingSchoolLookupClient(
        private val handler: suspend (String) -> SchoolLookupResult,
    ) : SchoolLookupClient {
        val calledCodes = mutableListOf<String>()
        override suspend fun lookupSchoolByCode(code: String): SchoolLookupResult {
            calledCodes += code
            return handler(code)
        }
    }

    private class RecordingLinkCodeClient(
        private val lookupHandler: suspend (orgId: String, code: String) -> LinkCodeLookupResult =
            { _, _ -> LinkCodeLookupResult.NotFound },
        private val previewHandler: suspend (orgId: String, childKey: String) -> LinkSummaryPreview =
            { _, childKey ->
                LinkSummaryPreview.Available(
                    summary = null,
                    childName = "Ananya Verma",
                    schoolDisplayName = "Sunrise Public School",
                    status = ChildEnrollmentStatus.ACTIVE,
                    guardianUids = emptyList(),
                )
            },
        private val redeemHandler: suspend (orgId: String, code: String, childKey: String, uid: String) -> SelfLinkWriteResult =
            { _, _, _, _ -> SelfLinkWriteResult.Success },
        private val fetchSummaryHandler: suspend (orgId: String, childKey: String) -> ChildSummaryMapper.MapResult? =
            { _, childKey ->
                ChildSummaryMapper.MapResult.Success(sampleSummary(childKey))
            },
    ) : ParentLinkCodeClient {
        val lookupCalls = mutableListOf<Pair<String, String>>()
        val redeemCalls = mutableListOf<String>()

        override suspend fun lookupLinkCode(orgId: String, code: String): LinkCodeLookupResult {
            lookupCalls += orgId to code
            return lookupHandler(orgId, code)
        }

        override suspend fun fetchSummaryForPreview(orgId: String, childKey: String, nowMs: Long): LinkSummaryPreview =
            previewHandler(orgId, childKey)

        override suspend fun redeemLinkBatch(
            orgId: String,
            code: String,
            childKey: String,
            uid: String,
            existingUsesLeft: Int,
            updatedAtMs: Long,
        ): SelfLinkWriteResult {
            redeemCalls += "$orgId~$code->$childKey"
            return redeemHandler(orgId, code, childKey, uid)
        }

        override suspend fun fetchLinkedChildSummary(
            orgId: String,
            childKey: String,
            nowMs: Long,
        ): ChildSummaryMapper.MapResult? = fetchSummaryHandler(orgId, childKey)

        override suspend fun unlinkSelfFromChildSummary(
            documentPath: String,
            uid: String,
            updatedAtMs: Long,
        ): UnlinkWriteResult = UnlinkWriteResult.Success
    }

    private fun locateSourceRoot(): File {
        val candidates = listOf(File("app/src/main"), File("src/main"))
        return candidates.firstOrNull { it.exists() } ?: candidates.first()
    }

    @Test
    fun `school code normalizer handles spaces hyphens fullwidth Hindi digits and length bounds`() {
        assertEquals("SCH01", SchoolCodeNormalizer.normalize("  sch - 01 "))
        assertEquals("ABC1234", SchoolCodeNormalizer.normalize("ａｂｃ－१२३४\u200B"))
        assertEquals("DEMO01", SchoolCodeNormalizer.normalize("　ｄｅｍｏ — ०१ "))
        assertEquals("ABCD", SchoolCodeNormalizer.normalize("a!@#b$%c^&d"))

        assertEquals(SchoolCodeNormalizer.ValidationResult.Empty, SchoolCodeNormalizer.validate("   ---  "))
        assertEquals(SchoolCodeNormalizer.ValidationResult.TooShort, SchoolCodeNormalizer.validate("AB-"))
        assertEquals(SchoolCodeNormalizer.ValidationResult.Valid("AB-3"), SchoolCodeNormalizer.validate("AB-3"))
        assertTrue(SchoolCodeNormalizer.validate("SCH1") is SchoolCodeNormalizer.ValidationResult.Valid)
        assertTrue(
            SchoolCodeNormalizer.validate("1234567890ABCDEF1234567890ABCD") is SchoolCodeNormalizer.ValidationResult.Valid,
        )
        assertEquals(
            SchoolCodeNormalizer.ValidationResult.TooLong,
            SchoolCodeNormalizer.validate("1234567890ABCDEF1234567890ABCDE"),
        )
    }

    @Test
    fun `orgCodes parser rejects missing invalid disabled documents and accepts valid records`() {
        assertEquals(
            SchoolLookupResult.NotFound,
            OrgCodeDocumentParser.parse("SCH01", exists = false, data = mapOf("orgId" to "org_1", "name" to "School")),
        )
        assertEquals(
            SchoolLookupResult.NotFound,
            OrgCodeDocumentParser.parse("SCH01", exists = true, data = null),
        )
        assertEquals(
            SchoolLookupResult.NotFound,
            OrgCodeDocumentParser.parse("SCH01", exists = true, data = mapOf("orgId" to 123, "name" to "School")),
        )
        assertEquals(
            SchoolLookupResult.NotFound,
            OrgCodeDocumentParser.parse("SCH01", exists = true, data = mapOf("orgId" to "org/1", "name" to "School")),
        )
        assertEquals(
            SchoolLookupResult.NotFound,
            OrgCodeDocumentParser.parse("SCH01", exists = true, data = mapOf("orgId" to "org 1", "name" to "School")),
        )
        assertEquals(
            SchoolLookupResult.NotFound,
            OrgCodeDocumentParser.parse(
                "SCH01",
                exists = true,
                data = mapOf("orgId" to "org_1", "name" to "School", "active" to false),
            ),
        )
        assertEquals(
            SchoolLookupResult.NotFound,
            OrgCodeDocumentParser.parse(
                "SCH01",
                exists = true,
                data = mapOf("orgId" to "org_1", "name" to "School", "revoked" to true),
            ),
        )

        val valid = OrgCodeDocumentParser.parse(
            "sch - 01",
            exists = true,
            data = mapOf("orgId" to " org_alpha ", "name" to " Sunrise Academy "),
        )
        assertEquals(
            SchoolLookupResult.Found(
                SchoolOrgRecord(code = "SCH-01", orgId = "org_alpha", name = "Sunrise Academy"),
            ),
            valid,
        )
    }

    @Test
    fun `child join token resolver combines confirmed school detects mismatch and cleans demo tokens`() {
        val confirmed = ConfirmedSchool(orgId = "orgAlpha12", name = "Sunrise Academy", code = "SCH01")

        // Bare child code -> combined with confirmed orgId (preserving orgId exact case)
        val bare = ChildJoinTokenResolver.resolve("ab-cd २३४५", confirmed, isDemoMode = false)
        assertEquals(
            ResolvedChildJoinToken.Ready(
                orgId = "orgAlpha12",
                code = "ABCD2345",
                fullToken = "orgAlpha12~ABCD2345",
                skippedSchoolStep = false,
                isDemoToken = false,
            ),
            bare,
        )

        // Pasted full token matching confirmed school -> allowed
        val matchingFull = ChildJoinTokenResolver.resolve("orgAlpha12 ~ abcd5678", confirmed, isDemoMode = false)
        assertTrue(matchingFull is ResolvedChildJoinToken.Ready)

        // Pasted full token for DIFFERENT school -> blocked as SchoolMismatch
        val mismatch = ChildJoinTokenResolver.resolve("orgOther99~ABCD5678", confirmed, isDemoMode = false)
        assertEquals(
            ResolvedChildJoinToken.SchoolMismatch(expectedOrgId = "orgAlpha12", tokenOrgId = "orgOther99"),
            mismatch,
        )

        // Ambiguous Crockford characters (I, L, O, U) flagged clearly
        val ambiguous = ChildJoinTokenResolver.resolve("ABCDILOU", confirmed, isDemoMode = false)
        assertEquals(ResolvedChildJoinToken.AmbiguousCharacters, ambiguous)

        // Demo mode accepts DEMO-CHILD1 / spaced Hindi digits
        val demoConfirmed = ConfirmedSchool(
            orgId = SchoolCodeNormalizer.DEMO_SCHOOL_ORG_ID,
            name = SchoolCodeNormalizer.DEMO_SCHOOL_NAME,
            code = SchoolCodeNormalizer.DEMO_SCHOOL_CODE,
        )
        val demoResolved = ChildJoinTokenResolver.resolve(" demo - child १ ", demoConfirmed, isDemoMode = true)
        assertTrue(demoResolved is ResolvedChildJoinToken.Ready && demoResolved.isDemoToken)
    }

    @Test
    fun `seeded fuzz test over 350 inputs keeps normalizer parser and resolver crash free`() {
        val rng = Random(20261213L)
        val glyphs = listOf(
            'a', 'z', 'B', 'K', '0', '9', ' ', '-', '—', '_', '~', '～', '/',
            '०', '५', '९', 'ａ', 'Ｚ', '３', '\u200B', '\n', '!', '#', 'I', 'O',
        )
        val confirmed = ConfirmedSchool(orgId = "org_Fuzz_1", name = "Fuzz School", code = "FUZZ1")

        repeat(360) { index ->
            val len = rng.nextInt(32)
            val raw = buildString(len) {
                repeat(len) { append(glyphs[rng.nextInt(glyphs.size)]) }
            }
            val normalizedSchool = SchoolCodeNormalizer.normalize(raw)
            assertTrue(normalizedSchool.all { it in 'A'..'Z' || it in '0'..'9' })

            val valResult = SchoolCodeNormalizer.validate(raw)
            if (valResult is SchoolCodeNormalizer.ValidationResult.Valid) {
                assertTrue(valResult.normalizedCode.length in 4..30)
            }

            val parsed = OrgCodeDocumentParser.parse(
                requestedCode = raw,
                exists = rng.nextBoolean(),
                data = if (index % 5 == 0) null else mapOf(
                    "orgId" to if (index % 3 == 0) 42 else raw,
                    "name" to raw,
                    "active" to (index % 7 != 0),
                ),
            )
            assertTrue(parsed is SchoolLookupResult.Found || parsed === SchoolLookupResult.NotFound)

            val resolved = ChildJoinTokenResolver.resolve(
                rawInput = raw,
                confirmedSchool = if (index % 2 == 0) confirmed else null,
                isDemoMode = index % 4 == 0,
            )
            if (resolved is ResolvedChildJoinToken.Ready && !resolved.isDemoToken) {
                assertTrue(resolved.fullToken.contains('~'))
                if (index % 2 == 0) {
                    assertEquals(confirmed.orgId, resolved.orgId)
                }
            }
        }
    }

    @Test
    fun `all E-LINK error codes map cleanly in Hindi and English with retry and fallback flags`() {
        LinkErrorCode.entries.forEach { code ->
            val en = LinkFlowErrorMapper.formatWithCode(app, AppLanguage.ENGLISH, code, 15)
            val hi = LinkFlowErrorMapper.formatWithCode(app, AppLanguage.HINDI, code, 15)
            assertTrue("${code.code} EN missing code", en.formattedMessage.endsWith("(${code.code})"))
            assertTrue("${code.code} HI missing code", hi.formattedMessage.endsWith("(${code.code})"))
            assertFalse("${code.code} EN blank", en.formattedMessage.substringBefore("(").isBlank())
            assertFalse("${code.code} HI blank", hi.formattedMessage.substringBefore("(").isBlank())
        }

        val perm = LinkFlowErrorMapper.fromSchoolLookupResult(
            app,
            AppLanguage.ENGLISH,
            SchoolLookupResult.PermissionDenied,
        )!!
        assertEquals(LinkErrorCode.SCHOOL_PERMISSION_DENIED, perm.errorCode)
        assertTrue(perm.suggestAdvancedToken)
        assertFalse(perm.isOfflineRetryable)

        val offline = LinkFlowErrorMapper.fromSchoolLookupResult(
            app,
            AppLanguage.ENGLISH,
            SchoolLookupResult.Offline,
        )!!
        assertEquals(LinkErrorCode.OFFLINE_OR_TIMEOUT, offline.errorCode)
        assertTrue(offline.isOfflineRetryable)
        assertFalse(offline.suggestAdvancedToken)
    }

    @Test
    fun `two-step viewmodel completes school lookup confirmation child link without waiting and keeps school for sibling`() = runTest {
        val prefs = FakePreferences()
        val schoolClient = RecordingSchoolLookupClient { code ->
            if (SchoolCodeNormalizer.normalize(code) == "SCH01") {
                SchoolLookupResult.Found(SchoolOrgRecord(code = "SCH01", orgId = "org_sun_1", name = "Sunrise Public School"))
            } else {
                SchoolLookupResult.NotFound
            }
        }
        val linkClient = RecordingLinkCodeClient(
            lookupHandler = { orgId, code ->
                LinkCodeLookupResult.Found(
                    LinkCodeRecord(
                        code = code,
                        orgId = orgId,
                        childKey = "stu_77",
                        childName = "Ananya Verma",
                        schoolDisplayName = "Sunrise Public School",
                        usesLeft = 1,
                        maxUses = 1,
                        revoked = false,
                    ),
                )
            },
        )
        val vm = AddChildFlowViewModel(
            application = app,
            schoolLookupClient = schoolClient,
            linkCodeClient = linkClient,
            preferences = prefs,
            nowProvider = { 1_796_000_000_000L },
        )
        advanceUntilIdle()
        assertEquals(AddChildStep.SCHOOL_CODE, vm.uiState.value.step)

        // Step 1: Enter and lookup school
        vm.onSchoolCodeInputChange("sch - ०1")
        assertEquals("SCH-01", vm.uiState.value.schoolCodeInput)
        vm.findSchool(language = AppLanguage.ENGLISH, isOnline = true, isDemoSession = false)
        advanceUntilIdle()

        assertEquals(listOf("SCH-01"), schoolClient.calledCodes)
        assertEquals("Sunrise Public School", vm.uiState.value.pendingSchoolConfirmation?.name)
        assertEquals(AddChildStep.SCHOOL_CODE, vm.uiState.value.step)

        // Middle popup: Confirm school
        vm.confirmPendingSchool()
        advanceUntilIdle()
        assertNull(vm.uiState.value.pendingSchoolConfirmation)
        assertEquals(AddChildStep.CHILD_CODE, vm.uiState.value.step)
        assertEquals(
            ConfirmedSchool(orgId = "org_sun_1", name = "Sunrise Public School", code = "SCH01"),
            prefs.currentConfirmedSchool(),
        )

        // Step 2: Enter bare child code -> immediate link without approval wait!
        vm.onChildCodeInputChange("ab23-cd45")
        vm.submitChildCode(
            guardianUid = "uid_parent_1",
            isOnline = true,
            isDemoSession = false,
            alreadyLinkedChildKeys = emptySet(),
            language = AppLanguage.ENGLISH,
        )
        advanceUntilIdle()

        assertEquals(listOf("org_sun_1" to "AB23CD45"), linkClient.lookupCalls)
        assertEquals(listOf("org_sun_1~AB23CD45->stu_77"), linkClient.redeemCalls)
        val event = vm.uiState.value.completedEvent
        assertNotNull(event)
        assertEquals("stu_77", event?.childId)
        assertEquals("Ananya linked", event?.message)
        // School remains saved for linking a 2nd child!
        assertNotNull(vm.uiState.value.confirmedSchool)
        assertEquals(AddChildStep.CHILD_CODE, vm.uiState.value.step)

        val diag = SchoolLookupDiagnosticsStore.current()
        assertEquals("SCH01", diag.schoolCodeEntered)
        assertEquals("...un_1", diag.orgIdTail)
        assertEquals("LINKED", diag.lookupResultLabel)
    }

    @Test
    fun `saved school jumps to step 2 on reopen change school resets and mismatched pasted token throws E-LINK-07`() = runTest {
        val saved = ConfirmedSchool(orgId = "org_alpha", name = "Alpha School", code = "ALPHA1")
        val prefs = FakePreferences(initialSchool = saved)
        val schoolClient = RecordingSchoolLookupClient { SchoolLookupResult.NotFound }
        val linkClient = RecordingLinkCodeClient()

        val vm = AddChildFlowViewModel(
            application = app,
            schoolLookupClient = schoolClient,
            linkCodeClient = linkClient,
            preferences = prefs,
        )
        advanceUntilIdle()

        // Opens directly at Step 2 with confirmed school
        vm.openAddChildDialog()
        assertEquals(AddChildStep.CHILD_CODE, vm.uiState.value.step)
        assertEquals(saved, vm.uiState.value.confirmedSchool)

        // Pasting full token from a DIFFERENT school fails locally with E-LINK-07 and zero Firestore calls
        vm.onChildCodeInputChange("org_other~ABCD2345")
        vm.submitChildCode(
            guardianUid = "uid_1",
            isOnline = true,
            isDemoSession = false,
            alreadyLinkedChildKeys = emptySet(),
            language = AppLanguage.ENGLISH,
        )
        advanceUntilIdle()
        assertEquals(LinkErrorCode.SCHOOL_MISMATCH, vm.uiState.value.childError?.errorCode)
        assertTrue(linkClient.lookupCalls.isEmpty())
        assertTrue(linkClient.redeemCalls.isEmpty())

        // Tapping Change school clears saved preference and returns to Step 1
        vm.changeSchool()
        advanceUntilIdle()
        assertEquals(AddChildStep.SCHOOL_CODE, vm.uiState.value.step)
        assertNull(vm.uiState.value.confirmedSchool)
        assertNull(prefs.currentConfirmedSchool())
    }

    @Test
    fun `school lookup failure modes map to E-LINK-01 E-LINK-02 E-LINK-03 and advanced full token fallback works`() = runTest {
        var nextResult: SchoolLookupResult = SchoolLookupResult.NotFound
        val schoolClient = RecordingSchoolLookupClient { nextResult }
        val linkClient = RecordingLinkCodeClient(
            lookupHandler = { orgId, code ->
                LinkCodeLookupResult.Found(
                    LinkCodeRecord(code = code, orgId = orgId, childKey = "stu_adv", usesLeft = 1),
                )
            },
        )
        val vm = AddChildFlowViewModel(
            application = app,
            schoolLookupClient = schoolClient,
            linkCodeClient = linkClient,
            preferences = FakePreferences(),
        )
        advanceUntilIdle()

        // NotFound -> E-LINK-01
        vm.onSchoolCodeInputChange("BAD01")
        vm.findSchool(AppLanguage.ENGLISH, isOnline = true, isDemoSession = false)
        advanceUntilIdle()
        assertEquals(LinkErrorCode.SCHOOL_NOT_FOUND, vm.uiState.value.schoolError?.errorCode)

        // PermissionDenied -> E-LINK-02 + suggestAdvancedToken
        nextResult = SchoolLookupResult.PermissionDenied
        vm.onSchoolCodeInputChange("DENY1")
        vm.findSchool(AppLanguage.ENGLISH, isOnline = true, isDemoSession = false)
        advanceUntilIdle()
        assertEquals(LinkErrorCode.SCHOOL_PERMISSION_DENIED, vm.uiState.value.schoolError?.errorCode)
        assertTrue(vm.uiState.value.schoolError?.suggestAdvancedToken == true)

        // Offline -> E-LINK-03 + isOfflineRetryable
        vm.onSchoolCodeInputChange("OFF01")
        vm.findSchool(AppLanguage.ENGLISH, isOnline = false, isDemoSession = false)
        advanceUntilIdle()
        assertEquals(LinkErrorCode.OFFLINE_OR_TIMEOUT, vm.uiState.value.schoolError?.errorCode)
        assertTrue(vm.uiState.value.schoolError?.isOfflineRetryable == true)

        // Switch to Advanced full link token and link immediately
        vm.openAdvancedFullToken()
        assertEquals(AddChildStep.ADVANCED_FULL_TOKEN, vm.uiState.value.step)
        vm.onAdvancedTokenInputChange("org_legacy~2345ABCD")
        vm.submitAdvancedFullToken(
            guardianUid = "uid_adv",
            isOnline = true,
            isDemoSession = false,
            alreadyLinkedChildKeys = emptySet(),
            language = AppLanguage.ENGLISH,
        )
        advanceUntilIdle()
        assertEquals("stu_adv", vm.uiState.value.completedEvent?.childId)
        assertEquals(listOf("org_legacy" to "2345ABCD"), linkClient.lookupCalls)
    }

    @Test
    fun `demo mode DEMO01 and DEMO-CHILD1 adds demo sibling to FakeParentDataSource with zero Firestore calls`() = runTest {
        val schoolClient = RecordingSchoolLookupClient {
            error("SchoolLookupClient must not be called in Demo Mode")
        }
        val linkClient = RecordingLinkCodeClient()
        val vm = AddChildFlowViewModel(
            application = app,
            schoolLookupClient = schoolClient,
            linkCodeClient = linkClient,
            preferences = FakePreferences(),
        )
        val fakeDataSource = FakeParentDataSource()
        advanceUntilIdle()

        val initialState = fakeDataSource.observeChildren("demo_user").first() as ParentChildrenLoadState.Success
        val initialCount = initialState.children.size

        vm.onSchoolCodeInputChange("demo-01")
        vm.findSchool(AppLanguage.ENGLISH, isOnline = false, isDemoSession = true)
        advanceUntilIdle()
        assertEquals(SchoolCodeNormalizer.DEMO_SCHOOL_NAME, vm.uiState.value.pendingSchoolConfirmation?.name)

        vm.confirmPendingSchool()
        advanceUntilIdle()
        assertEquals(AddChildStep.CHILD_CODE, vm.uiState.value.step)

        vm.onChildCodeInputChange("DEMO-CHILD1")
        vm.submitChildCode(
            guardianUid = null,
            isOnline = false,
            isDemoSession = true,
            alreadyLinkedChildKeys = emptySet(),
            language = AppLanguage.HINDI,
        )
        advanceUntilIdle()

        val updatedState = fakeDataSource.observeChildren("demo_user").first() as ParentChildrenLoadState.Success
        val updatedChildren = updatedState.children
        assertEquals(initialCount + 1, updatedChildren.size)
        assertTrue(updatedChildren.any { it.child.id == "demo_joined_1" && it.child.schoolLabelEn == SchoolCodeNormalizer.DEMO_SCHOOL_NAME })
        assertEquals(0, schoolClient.calledCodes.size)
        assertEquals(0, linkClient.lookupCalls.size)
        assertEquals(0, linkClient.redeemCalls.size)
    }

    @Test
    fun `step 1 card renders school lookup error fallback and button cleanly at 320dp 1_3x dark mode`() {
        var findClicks = 0
        var fallbackClicks = 0

        val step1State = AddChildFlowUiState(
            step = AddChildStep.SCHOOL_CODE,
            schoolCodeInput = "SCH01",
            schoolError = LinkFlowErrorMapper.fromSchoolLookupResult(
                app,
                AppLanguage.ENGLISH,
                SchoolLookupResult.PermissionDenied,
            ),
        )

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            SchoolParentTheme(darkTheme = true, dynamicColor = false) {
                CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, 1.3f)) {
                    Column(
                        modifier = Modifier
                            .width(320.dp)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                    ) {
                        TwoStepAddChildCard(
                            state = step1State,
                            isDemoSession = false,
                            onSchoolCodeChange = {},
                            onFindSchool = { findClicks++ },
                            onChangeSchool = {},
                            onChildCodeChange = {},
                            onSubmitChildCode = {},
                            onAdvancedTokenChange = {},
                            onSubmitAdvancedToken = {},
                            onOpenAdvancedToken = { fallbackClicks++ },
                            onBackToTwoStep = {},
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("find_school_heading").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("school_code_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("school_lookup_error_box").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("E-LINK-02", substring = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("school_lookup_use_full_code_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("find_school_button").performScrollTo().assertIsEnabled().performClick()
        assertEquals(1, fallbackClicks)
        assertEquals(1, findClicks)
    }

    @Test
    fun `school confirmation popup renders school name and yes-no actions at 320dp 1_3x dark mode`() {
        var confirmYes = 0
        var confirmNo = 0

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            SchoolParentTheme(darkTheme = true, dynamicColor = false) {
                CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, 1.3f)) {
                    Box(modifier = Modifier.width(320.dp)) {
                        SchoolConfirmationDialog(
                            school = SchoolOrgRecord(code = "SCH01", orgId = "org_1", name = "Sunrise Public Academy"),
                            onConfirm = { confirmYes++ },
                            onSearchAgain = { confirmNo++ },
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("school_confirm_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("school_confirm_name").assertTextContains("Sunrise Public Academy")
        composeRule.onNodeWithTag("school_confirm_yes_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("school_confirm_no_button").performScrollTo().performClick()
        assertEquals(1, confirmYes)
        assertEquals(1, confirmNo)
    }

    @Test
    fun `step 2 card renders confirmed school banner change school and mismatched token guard at 320dp 1_3x dark mode`() {
        var changeClicks = 0
        val step2State = AddChildFlowUiState(
            step = AddChildStep.CHILD_CODE,
            confirmedSchool = ConfirmedSchool(orgId = "org_alpha", name = "Sunrise Public Academy", code = "SCH01"),
            childCodeInput = "org_beta~ABCD2345",
        )
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            SchoolParentTheme(darkTheme = true, dynamicColor = false) {
                CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, 1.3f)) {
                    Column(
                        modifier = Modifier
                            .width(320.dp)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                    ) {
                        TwoStepAddChildCard(
                            state = step2State,
                            isDemoSession = false,
                            onSchoolCodeChange = {},
                            onFindSchool = {},
                            onChangeSchool = { changeClicks++ },
                            onChildCodeChange = {},
                            onSubmitChildCode = {},
                            onAdvancedTokenChange = {},
                            onSubmitAdvancedToken = {},
                            onOpenAdvancedToken = {},
                            onBackToTwoStep = {},
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirmed_school_name").performScrollTo().assertTextContains("Sunrise Public Academy")
        composeRule.onNodeWithTag("child_code_submit_button").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithTag("change_school_button").performScrollTo().performClick()
        assertEquals(1, changeClicks)
    }

    @Test
    fun `LinkCheckScreen displays School lookup card and shareable report includes SchoolLookup diagnostics`() {
        SchoolLookupDiagnosticsStore.recordLookup(
            schoolCodeEntered = "SCH01",
            orgId = "org_demo_fa99",
            schoolName = "Sunrise Public Academy",
            resultLabel = "NOT_FOUND",
            errorCode = "E-LINK-01",
            nowMs = 1_796_000_000_000L,
        )
        val snapshot = SchoolLookupDiagnosticsStore.current()
        val report = LinkCheckReport(
            executedAtMs = 1_796_000_000_000L,
            appVersion = "1.0",
            databaseId = "ai-studio-android-cpirepor-c096c7ab-e70c-4a6e-a857-45480b7c6954",
            readsUsed = 0,
            maxReads = 4,
            steps = emptyList(),
        )
        assertTrue(report.toShareableReport().contains("SchoolLookup: code=SCH01, orgIdTail=...fa99, result=NOT_FOUND, err=E-LINK-01"))

        composeRule.setContent {
            SchoolParentTheme(darkTheme = true, dynamicColor = false) {
                Box(modifier = Modifier.width(320.dp).fillMaxHeight()) {
                    LinkCheckScreen(
                        uid = "uid_abc_1234",
                        isDemoUser = false,
                        isOnline = true,
                        isUsingFirestore = true,
                        selectedChildDocumentPath = null,
                        onRunDiagnostics = { report },
                        onBack = {},
                        isDemoSession = false,
                        schoolLookupDiagnostic = snapshot,
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("link_check_school_lookup_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("link_check_school_code_text").assertTextContains("SCH01", substring = true)
        composeRule.onNodeWithTag("link_check_school_org_tail_text").assertTextContains("...fa99", substring = true)
        composeRule.onNodeWithTag("link_check_school_last_error_text").assertTextContains("E-LINK-01", substring = true)
    }

    @Test
    fun `new V2 files perform zero Firestore writes and zero orgCodes collection queries while ParentAppViewModel stays untouched`() {
        val mainDir = locateSourceRoot()
        val schoolLookupFile = File(mainDir, "java/com/example/parent/data/SchoolCodeLookup.kt")
        val viewModelFile = File(mainDir, "java/com/example/parent/ui/state/AddChildFlowViewModel.kt")
        val parentVmFile = File(mainDir, "java/com/example/parent/ui/state/ParentAppViewModel.kt")

        assertTrue(schoolLookupFile.exists())
        assertTrue(viewModelFile.exists())
        assertTrue(parentVmFile.readLines().size <= 1_410)

        val forbiddenTokens = listOf(
            "WriteBatch", ".batch(", "runTransaction", ".update(", ".set(", ".delete(",
            "collectionGroup(\"orgCodes\")", ".whereEqualTo(", ".whereArrayContains(",
        )
        listOf(schoolLookupFile, viewModelFile).forEach { file ->
            val src = file.readText()
            forbiddenTokens.forEach { token ->
                assertFalse("Forbidden token '$token' in ${file.name}", src.contains(token))
            }
        }

        val lookupSrc = schoolLookupFile.readText()
        assertTrue(lookupSrc.contains(".collection(COLLECTION_ORG_CODES)"))
        assertTrue(lookupSrc.contains("val docId = orgCodeDocId(cleanCode)"))
        assertTrue(lookupSrc.contains(".document(docId)"))
        assertTrue(lookupSrc.contains(".get(Source.SERVER)"))
    }

    private companion object {
        fun sampleSummary(childId: String): ChildSummary = ChildSummary(
            child = ChildProfile(
                id = childId,
                nameHi = "अनन्या वर्मा",
                nameEn = "Ananya Verma",
                className = "5",
                section = "A",
                rollNumber = "12",
                schoolLabelHi = "सनराइज स्कूल",
                schoolLabelEn = "Sunrise Public School",
                status = ChildEnrollmentStatus.ACTIVE,
            ),
            attendanceSummary = AttendanceSummary(
                childId = childId,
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
                childId = childId,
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
    }
}
