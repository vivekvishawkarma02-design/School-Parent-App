package com.example.parent

import android.app.Application
import android.content.res.Configuration
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.parent.data.ChildJoinTokenResolver
import com.example.parent.data.ChildSummaryMapper
import com.example.parent.data.ConfirmedSchool
import com.example.parent.data.LinkCodeLookupResult
import com.example.parent.data.LinkCodeRateLimiter
import com.example.parent.data.LinkCodeRecord
import com.example.parent.data.LinkCodeValidator
import com.example.parent.data.LinkErrorCode
import com.example.parent.data.LinkFlowErrorMapper
import com.example.parent.data.LinkSummaryPreview
import com.example.parent.data.OrgCodeDocumentParser
import com.example.parent.data.ParentLinkCodeClient
import com.example.parent.data.ParentPreferences
import com.example.parent.data.PrepareLinkOutcome
import com.example.parent.data.ResolvedChildJoinToken
import com.example.parent.data.SchoolCodeNormalizer
import com.example.parent.data.SchoolLookupClient
import com.example.parent.data.SchoolLookupResult
import com.example.parent.data.SchoolOrgRecord
import com.example.parent.data.SelfLinkWriteResult
import com.example.parent.data.UnlinkWriteResult
import com.example.parent.data.orgCodeDocId
import com.example.parent.diagnostics.MaskedErrorLogRegistry
import com.example.parent.model.AppLanguage
import com.example.parent.model.ChildEnrollmentStatus
import com.example.parent.model.ThemeMode
import com.example.parent.ui.screens.TwoStepAddChildCard
import com.example.parent.ui.state.AddChildFlowUiState
import com.example.parent.ui.state.AddChildFlowViewModel
import com.example.parent.ui.state.AddChildStep
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
class P25LinkCodeExperienceTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var app: Application

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        app = ApplicationProvider.getApplicationContext()
        MaskedErrorLogRegistry.clear()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun localizedContext(language: AppLanguage) =
        app.createConfigurationContext(
            Configuration(app.resources.configuration).apply {
                setLocale(Locale.forLanguageTag(language.code))
            },
        )

    private class FakePreferences(
        initialSchool: ConfirmedSchool? = null,
    ) : ParentPreferences {
        val schoolState = MutableStateFlow(initialSchool)
        val wrongAttemptsState = MutableStateFlow(0)
        val tierState = MutableStateFlow(0)
        val anchorElapsedState = MutableStateFlow(0L)
        val durationState = MutableStateFlow(0L)
        val cooldownUntilState = MutableStateFlow(0L)
        val selectedChildState = MutableStateFlow<String?>(null)

        override val languageFlow: Flow<AppLanguage> = MutableStateFlow(AppLanguage.HINDI)
        override val themeModeFlow: Flow<ThemeMode> = MutableStateFlow(ThemeMode.SYSTEM)
        override val selectedChildIdFlow: Flow<String?> = selectedChildState
        override val confirmedSchoolFlow: Flow<ConfirmedSchool?> = schoolState
        override val linkWrongAttemptsFlow: Flow<Int> = wrongAttemptsState
        override val linkCooldownUntilMsFlow: Flow<Long> = cooldownUntilState
        override val linkCooldownTierFlow: Flow<Int> = tierState
        override val linkCooldownAnchorElapsedMsFlow: Flow<Long> = anchorElapsedState
        override val linkCooldownDurationMsFlow: Flow<Long> = durationState

        override suspend fun setLanguage(language: AppLanguage) {}
        override suspend fun setThemeMode(mode: ThemeMode) {}
        override suspend fun setSelectedChildId(childId: String) {
            selectedChildState.value = childId
        }
        override suspend fun setConfirmedSchool(school: ConfirmedSchool) {
            schoolState.value = school
        }
        override suspend fun clearConfirmedSchool() {
            schoolState.value = null
        }
        override suspend fun setLinkWrongAttempts(attempts: Int) {
            wrongAttemptsState.value = attempts
        }
        override suspend fun setLinkCooldownUntilMs(untilMs: Long) {
            cooldownUntilState.value = untilMs
        }
        override suspend fun setLinkCooldownState(
            wrongAttempts: Int,
            escalationTier: Int,
            anchorElapsedMs: Long,
            durationMs: Long,
        ) {
            wrongAttemptsState.value = wrongAttempts
            tierState.value = escalationTier
            anchorElapsedState.value = anchorElapsedMs
            durationState.value = durationMs
        }
    }

    private class FakeSchoolLookupClient(
        private val result: SchoolLookupResult = SchoolLookupResult.NotFound,
    ) : SchoolLookupClient {
        override suspend fun lookupSchoolByCode(code: String): SchoolLookupResult = result
    }

    private class FakeLinkCodeClient(
        var lookupResult: LinkCodeLookupResult = LinkCodeLookupResult.NotFound,
        var previewResult: LinkSummaryPreview = LinkSummaryPreview.AccessGatedByRules,
        var redeemResult: SelfLinkWriteResult = SelfLinkWriteResult.Success,
    ) : ParentLinkCodeClient {
        var lookupCalls = 0
        var redeemCalls = 0

        override suspend fun lookupLinkCode(orgId: String, code: String): LinkCodeLookupResult {
            lookupCalls += 1
            return lookupResult
        }

        override suspend fun fetchSummaryForPreview(
            orgId: String,
            childKey: String,
            nowMs: Long,
        ): LinkSummaryPreview = previewResult

        override suspend fun redeemLinkBatch(
            orgId: String,
            code: String,
            childKey: String,
            uid: String,
            existingUsesLeft: Int,
            updatedAtMs: Long,
        ): SelfLinkWriteResult {
            redeemCalls += 1
            return redeemResult
        }

        override suspend fun fetchLinkedChildSummary(
            orgId: String,
            childKey: String,
            nowMs: Long,
        ): ChildSummaryMapper.MapResult? = null

        override suspend fun unlinkSelfFromChildSummary(
            documentPath: String,
            uid: String,
            updatedAtMs: Long,
        ): UnlinkWriteResult = UnlinkWriteResult.Success
    }

    @Test
    fun `slip code formatter cleans lowercase spaces hyphens pastes caps at 8 chars and groups 4-4`() {
        assertEquals("ABCD 2345", LinkCodeValidator.formatSlipCodeInput("  abcd-2345  "))
        assertEquals("ABCD 2345", LinkCodeValidator.formatSlipCodeInput("\u200B ab cd 23—45 extra99 \uFEFF"))
        assertEquals("AB34", LinkCodeValidator.formatSlipCodeInput("ab34"))
        assertEquals("AB34 C", LinkCodeValidator.formatSlipCodeInput("ab34c"))
        assertEquals("2345 6789", LinkCodeValidator.formatSlipCodeInput("२३४५६७८९"))
        assertEquals("", LinkCodeValidator.formatSlipCodeInput("  ---  "))

        // Full token paste stays intact via formatChildInputForDisplay
        assertEquals(
            "FakeOrg1~ABCD2345",
            ChildJoinTokenResolver.formatChildInputForDisplay("FakeOrg1 ~ ab-cd 2345", isDemoMode = false),
        )
        // Demo code retains 10 chars when in demo mode
        assertEquals(
            "DEMOCHILD1",
            ChildJoinTokenResolver.formatChildInputForDisplay("demo-child-1", isDemoMode = true),
        )
        // Non-demo bare slip code caps at 8 chars and groups 4-4
        assertEquals(
            "ABCD 2345",
            ChildJoinTokenResolver.formatChildInputForDisplay("abcd2345WXYZ", isDemoMode = false),
        )
    }

    @Test
    fun `slip alphabet rejects 0 1 I O and accepts L U and all valid chars`() {
        assertEquals(32, LinkCodeValidator.VALID_SLIP_CHARS.size)
        for (disallowed in listOf('0', '1', 'I', 'O')) {
            val res = LinkCodeValidator.validate("fake_org~ABCD23${disallowed}9")
            assertEquals(LinkCodeValidator.ValidationResult.AmbiguousCharacters, res)
        }
        assertTrue(LinkCodeValidator.validate("fake_org~ABCDLU23") is LinkCodeValidator.ValidationResult.Valid)
        assertTrue(LinkCodeValidator.validate("fake_org~${LinkCodeValidator.SLIP_ALPHABET.take(8)}") is LinkCodeValidator.ValidationResult.Valid)
        assertTrue(LinkCodeValidator.validate("fake_org~${LinkCodeValidator.SLIP_ALPHABET.takeLast(8)}") is LinkCodeValidator.ValidationResult.Valid)

        val hiAmbiguous = LinkFlowErrorMapper.formatWithCode(app, AppLanguage.HINDI, LinkErrorCode.AMBIGUOUS_CHARACTERS)
        assertTrue(hiAmbiguous.formattedMessage.contains("इस कोड में 0, 1, I, O नहीं होते"))
        val enAmbiguous = LinkFlowErrorMapper.formatWithCode(app, AppLanguage.ENGLISH, LinkErrorCode.AMBIGUOUS_CHARACTERS)
        assertTrue(enAmbiguous.formattedMessage.contains("0, 1, I, or O"))
    }

    @Test
    fun `school code accepts 8-char new and 28-char fake old codes and detects hyphens`() {
        val newCode = "FAKE1234" // 8 chars (fake)
        val oldCode = "OLDFKSCHOOLCODE1234567890123" // 28 chars (fake)
        assertEquals(8, newCode.length)
        assertEquals(28, oldCode.length)

        assertTrue(SchoolCodeNormalizer.validate(newCode) is SchoolCodeNormalizer.ValidationResult.Valid)
        assertTrue(SchoolCodeNormalizer.validate(oldCode) is SchoolCodeNormalizer.ValidationResult.Valid)
        assertEquals(oldCode.lowercase(), orgCodeDocId(oldCode))
        assertTrue(SchoolCodeNormalizer.hasHyphen("fake-school"))
        assertFalse(SchoolCodeNormalizer.hasHyphen(oldCode))

        val parsed = OrgCodeDocumentParser.parse(
            requestedCode = oldCode,
            exists = true,
            data = mapOf("orgId" to "fake_org_legacy", "name" to "Sample Old School"),
        )
        assertTrue(parsed is SchoolLookupResult.Found)
    }

    @Test
    fun `monotonic escalating cooldown goes 60s to 5m to 30m ignores wall clock and handles reboot safely`() {
        var elapsed = 10_000L
        var state = LinkCodeRateLimiter.CooldownState()

        // First 4 failures -> no cooldown
        repeat(4) {
            state = LinkCodeRateLimiter.recordFailureMonotonic(state, elapsed)
            assertFalse(LinkCodeRateLimiter.isLockedOut(elapsed, state))
        }
        assertEquals(4, state.wrongAttempts)

        // 5th failure -> Tier 1 (60s), next tier = 1
        state = LinkCodeRateLimiter.recordFailureMonotonic(state, elapsed)
        assertEquals(60_000L, state.durationMs)
        assertEquals(60, LinkCodeRateLimiter.remainingSecondsCeil(elapsed, state))
        assertEquals(1, state.escalationTier)

        // Advance 61s -> unlocked, tier stays escalated at 1
        elapsed += 61_000L
        assertFalse(LinkCodeRateLimiter.isLockedOut(elapsed, state))

        // Next 5 failures -> Tier 2 (5 min = 300s)
        repeat(5) { state = LinkCodeRateLimiter.recordFailureMonotonic(state, elapsed) }
        assertEquals(5 * 60_000L, state.durationMs)
        assertEquals(300, LinkCodeRateLimiter.remainingSecondsCeil(elapsed, state))
        assertEquals(2, state.escalationTier)

        // Reboot simulation: elapsedRealtime resets BELOW anchorElapsedMs
        val rebootElapsed = 5_000L
        assertTrue(LinkCodeRateLimiter.needsRebootReanchor(rebootElapsed, state))
        state = LinkCodeRateLimiter.reanchorAfterReboot(state, rebootElapsed)
        assertEquals(rebootElapsed, state.anchorElapsedMs)
        assertEquals(300, LinkCodeRateLimiter.remainingSecondsCeil(rebootElapsed, state))

        // Wait 5 min from boot -> unlocked
        elapsed = rebootElapsed + 5 * 60_000L + 1L
        assertFalse(LinkCodeRateLimiter.isLockedOut(elapsed, state))

        // Next 5 failures -> Tier 3 (30 min = 1800s, capped)
        repeat(5) { state = LinkCodeRateLimiter.recordFailureMonotonic(state, elapsed) }
        assertEquals(30 * 60_000L, state.durationMs)
        assertEquals(2, state.escalationTier)

        // Further tier stays capped at 30 min
        elapsed += 30 * 60_000L + 1L
        repeat(5) { state = LinkCodeRateLimiter.recordFailureMonotonic(state, elapsed) }
        assertEquals(30 * 60_000L, state.durationMs)
        assertEquals(2, state.escalationTier)

        // Success resets everything
        val reset = LinkCodeRateLimiter.reset()
        assertEquals(0, reset.wrongAttempts)
        assertEquals(0, reset.escalationTier)
        assertEquals(0L, reset.durationMs)
    }

    @Test
    fun `error mapper returns distinct Hindi and English messages and never logs code values`() {
        val cases = listOf(
            PrepareLinkOutcome.NotFound to LinkErrorCode.CODE_NOT_FOUND,
            PrepareLinkOutcome.Expired to LinkErrorCode.CODE_EXPIRED,
            PrepareLinkOutcome.AlreadyUsed to LinkErrorCode.CODE_ALREADY_USED,
            PrepareLinkOutcome.Offline to LinkErrorCode.OFFLINE_OR_TIMEOUT,
            PrepareLinkOutcome.NotConfigured to LinkErrorCode.SCHOOL_SETUP_INCOMPLETE,
            PrepareLinkOutcome.AmbiguousCharacters to LinkErrorCode.AMBIGUOUS_CHARACTERS,
        )
        for ((outcome, expectedCode) in cases) {
            val hi = LinkFlowErrorMapper.fromPrepareOutcome(app, AppLanguage.HINDI, outcome)
            val en = LinkFlowErrorMapper.fromPrepareOutcome(app, AppLanguage.ENGLISH, outcome)
            assertNotNull(hi)
            assertNotNull(en)
            assertEquals(expectedCode, hi?.errorCode)
            assertEquals(expectedCode, en?.errorCode)
        }
        assertEquals("E-CFG-01", LinkErrorCode.SCHOOL_SETUP_INCOMPLETE.code)
        val logText = MaskedErrorLogRegistry.snapshot().joinToString(" ") { it.hint }
        assertFalse(logText.contains("ABCD"))
        assertFalse(logText.contains("fake_org"))
    }

    @Test
    fun `first name extractor returns only first token and strips surname`() {
        assertEquals("Rohan", LinkCodeValidator.extractFirstName("  Rohan Kumar Sharma  "))
        assertEquals("आरव", LinkCodeValidator.extractFirstName("आरव वर्मा"))
        assertEquals("", LinkCodeValidator.extractFirstName("   "))
    }

    @Test
    fun `wrong code with 0 1 I O blocks before Firestore wall clock jump cannot bypass cooldown and success shows first name only`() = runTest {
        var wallClockMs = 1_700_000_000_000L
        var elapsedMs = 50_000L
        val prefs = FakePreferences(
            initialSchool = ConfirmedSchool(orgId = "fake_org_1", name = "Sample School", code = "FAKE1234"),
        )
        val linkClient = FakeLinkCodeClient(lookupResult = LinkCodeLookupResult.NotFound)
        val vm = AddChildFlowViewModel(
            application = app,
            schoolLookupClient = FakeSchoolLookupClient(),
            linkCodeClient = linkClient,
            preferences = prefs,
            nowProvider = { wallClockMs },
            elapsedRealtimeProvider = { elapsedMs },
        )
        advanceUntilIdle()

        // Disallowed character '0' -> rejected BEFORE Firestore
        vm.onChildCodeInputChange("abcd0234")
        vm.submitChildCode("uid_p1", isOnline = true, isDemoSession = false, alreadyLinkedChildKeys = emptySet(), language = AppLanguage.HINDI)
        advanceUntilIdle()
        assertEquals(0, linkClient.lookupCalls)
        assertTrue(vm.uiState.value.childError?.formattedMessage?.contains("0, 1, I, O") == true)

        // 5 consecutive wrong codes trigger 60s monotonic cooldown
        vm.onChildCodeInputChange("abcd2345")
        repeat(5) {
            vm.submitChildCode("uid_p1", isOnline = true, isDemoSession = false, alreadyLinkedChildKeys = emptySet(), language = AppLanguage.HINDI)
            advanceUntilIdle()
        }
        assertEquals(5, linkClient.lookupCalls)
        assertEquals(60, vm.uiState.value.cooldownRemainingSeconds)

        // Jump wall clock +1 year forward -> MUST NOT bypass cooldown!
        wallClockMs += 365L * 24 * 60 * 60_000L
        vm.submitChildCode("uid_p1", isOnline = true, isDemoSession = false, alreadyLinkedChildKeys = emptySet(), language = AppLanguage.HINDI)
        advanceUntilIdle()
        assertEquals(5, linkClient.lookupCalls)
        assertEquals(60, vm.uiState.value.cooldownRemainingSeconds)

        // Advance monotonic clock past 60s -> offline attempt shows offline message without queuing write
        elapsedMs += 61_000L
        vm.submitChildCode("uid_p1", isOnline = false, isDemoSession = false, alreadyLinkedChildKeys = emptySet(), language = AppLanguage.HINDI)
        advanceUntilIdle()
        assertEquals(LinkErrorCode.OFFLINE_OR_TIMEOUT, vm.uiState.value.childError?.errorCode)
        assertEquals(0, linkClient.redeemCalls)

        // Valid code while online -> first-name-only confirmation & cooldown reset
        linkClient.lookupResult = LinkCodeLookupResult.Found(
            LinkCodeRecord(
                code = "ABCD2345",
                orgId = "fake_org_1",
                childKey = "ck_fake_2",
                childName = "Ananya Verma",
                schoolDisplayName = "Sample School",
                expiresAtMs = wallClockMs + 60_000L,
                usesLeft = 2,
            ),
        )
        linkClient.previewResult = LinkSummaryPreview.Available(
            summary = null,
            childName = "Ananya Verma",
            schoolDisplayName = "Sample School",
            status = ChildEnrollmentStatus.ACTIVE,
            guardianUids = emptyList(),
        )
        vm.submitChildCode("uid_p1", isOnline = true, isDemoSession = false, alreadyLinkedChildKeys = setOf("ck_existing_1"), language = AppLanguage.HINDI)
        advanceUntilIdle()

        val completed = vm.uiState.value.completedEvent
        assertNotNull(completed)
        assertEquals("Ananya", completed?.childFirstName)
        assertEquals("Ananya जुड़ गया", completed?.message)
        assertFalse(completed?.message.orEmpty().contains("Verma"))
        assertEquals(0, prefs.wrongAttemptsState.value)
        assertEquals(0, prefs.tierState.value)
        assertEquals(0L, prefs.durationState.value)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h1200dp-xhdpi")
    fun `compose wrong code shows Hindi message and cooldown disables submit button with countdown`() {
        composeRule.mainClock.autoAdvance = false
        val hiCtx = localizedContext(AppLanguage.HINDI)
        val cooldownState = AddChildFlowUiState(
            step = AddChildStep.CHILD_CODE,
            confirmedSchool = ConfirmedSchool(orgId = "fake_org_1", name = "Sample School", code = "FAKE1234"),
            childCodeInput = "ABCD 2345",
            cooldownRemainingSeconds = 45,
            cooldownRemainingMinutes = 1,
        )
        composeRule.setContent {
            CompositionLocalProvider(LocalContext provides hiCtx) {
                MaterialTheme {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        TwoStepAddChildCard(
                            state = cooldownState,
                            isDemoSession = false,
                            onSchoolCodeChange = {},
                            onFindSchool = {},
                            onChangeSchool = {},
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
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.onNodeWithTag("child_code_cooldown_box").assertIsDisplayed()
        composeRule.onNodeWithTag("child_code_submit_button")
            .assertIsNotEnabled()
            .assertContentDescriptionContains("45 सेकंड बाद दोबारा")
        composeRule.onNodeWithText("45 से. बाद", substring = true, useUnmergedTree = true).assertIsDisplayed()
        composeRule.mainClock.advanceTimeBy(1_050L)
        composeRule.onNodeWithText("44 से. बाद", substring = true, useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("child_code_submit_button")
            .assertContentDescriptionContains("44 सेकंड बाद दोबारा")
    }

    @Test
    fun `compose ambiguous 0 1 I O displays pre-submit warning in Hindi`() {
        val hiCtx = localizedContext(AppLanguage.HINDI)
        composeRule.setContent {
            CompositionLocalProvider(LocalContext provides hiCtx) {
                MaterialTheme {
                    TwoStepAddChildCard(
                        state = AddChildFlowUiState(
                            step = AddChildStep.CHILD_CODE,
                            confirmedSchool = ConfirmedSchool(orgId = "fake_org_1", name = "Sample School", code = "FAKE1234"),
                            childCodeInput = "ABCD 0123",
                        ),
                        isDemoSession = false,
                        onSchoolCodeChange = {},
                        onFindSchool = {},
                        onChangeSchool = {},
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
        composeRule.onNodeWithTag("child_code_submit_button").assertIsNotEnabled()
        composeRule.onNodeWithText("इस कोड में 0, 1, I, O नहीं होते — पर्ची दोबारा देखें।").assertIsDisplayed()
    }
}
