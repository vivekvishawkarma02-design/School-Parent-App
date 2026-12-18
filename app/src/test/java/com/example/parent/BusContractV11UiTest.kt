package com.example.parent

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.parent.bus.BusBoardingStatus
import com.example.parent.bus.BusEtaEstimate
import com.example.parent.bus.BusLatLng
import com.example.parent.bus.BusLiveSnapshot
import com.example.parent.bus.BusLiveState
import com.example.parent.bus.BusLiveStatusCode
import com.example.parent.bus.BusLiveStatusNoteCode
import com.example.parent.bus.BusShift
import com.example.parent.bus.BusTrackingEngine
import com.example.parent.bus.BusTripStatus
import com.example.parent.bus.ChildBusStatus
import com.example.parent.ui.screens.BusTrackingScreen
import com.example.parent.ui.state.BusTrackingUiState
import com.example.parent.ui.theme.LocalReduceMotion
import com.example.parent.ui.theme.SchoolParentTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.ZonedDateTime
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "hi-w420dp-h800dp")
class BusContractV11UiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val rawEnumTokens = listOf("RUNNING", "DELAYED", "BREAKDOWN", "ARRIVED", "ENDED", "TRAFFIC", "TYRE", "ENGINE")

    private fun istMs(hour: Int, minute: Int): Long =
        ZonedDateTime.of(2026, 12, 17, hour, minute, 0, 0, BusTrackingEngine.IST_ZONE).toInstant().toEpochMilli()

    private fun sampleSnapshot(
        status: BusTripStatus = BusTripStatus.ACTIVE,
        statusCode: BusLiveStatusCode? = null,
        statusNoteCode: BusLiveStatusNoteCode? = null,
        withCoords: Boolean = true,
    ): BusLiveSnapshot = BusLiveSnapshot(
        orgId = "o1",
        busKey = "b1",
        status = status,
        shift = BusShift.MORNING,
        lat = if (withCoords) 28.615 else null,
        lng = if (withCoords) 77.210 else null,
        updatedAtMs = istMs(8, 0),
        statusCode = statusCode,
        statusNoteCode = statusNoteCode,
    )

    private fun baseV11State(
        liveState: BusLiveState = BusLiveState.Live(sampleSnapshot(), BusEtaEstimate(minutes = 6), ageMinutes = 1),
        childShift: BusShift? = BusShift.BOTH,
        morning: ChildBusStatus? = ChildBusStatus("20261217", BusBoardingStatus.WAITING),
        evening: ChildBusStatus? = ChildBusStatus("20261217", BusBoardingStatus.WAITING),
        contractV11Enabled: Boolean = true,
        googleMapsTarget: BusLatLng? = BusLatLng(28.615, 77.210),
    ): BusTrackingUiState = BusTrackingUiState(
        childKey = "c1",
        orgId = "o1",
        busKey = "b1",
        busName = "Route 1",
        busNumber = "UP32-AB-1234",
        childStopName = "Civil Lines",
        isFeatureEnabled = true,
        liveState = liveState,
        googleMapsTarget = googleMapsTarget,
        isContractV11Enabled = contractV11Enabled,
        childTransportShift = childShift,
        morningBoardingStatus = morning,
        eveningBoardingStatus = evening,
    )

    private fun renderScreen(
        state: BusTrackingUiState,
        isHindi: Boolean = true,
        fontScale: Float = 1.3f,
        widthDp: Int = 320,
        reduceMotion: Boolean = false,
        onSelectShift: (BusShift) -> Unit = {},
    ) {
        composeRule.setContent {
            val baseCtx = LocalContext.current
            val localeTag = if (isHindi) "hi" else "en"
            val localizedCtx = if (baseCtx.resources.configuration.locales[0]?.language == localeTag) {
                baseCtx
            } else {
                val cfg = Configuration(baseCtx.resources.configuration)
                cfg.setLocale(Locale.forLanguageTag(localeTag))
                baseCtx.createConfigurationContext(cfg)
            }
            val currentDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalContext provides localizedCtx,
                LocalDensity provides Density(currentDensity.density, fontScale = fontScale),
                LocalReduceMotion provides reduceMotion,
            ) {
                SchoolParentTheme(isHindi = isHindi) {
                    Box(modifier = Modifier.width(widthDp.dp).height(640.dp)) {
                        BusTrackingScreen(
                            uiState = state,
                            isHindi = isHindi,
                            onBack = {},
                            onSelectShift = onSelectShift,
                            onTapToContinue = {},
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun collectAllSemanticsText(): List<String> {
        val out = mutableListOf<String>()
        fun walk(node: SemanticsNode) {
            node.config.getOrElseNullable(SemanticsProperties.Text) { null }?.forEach { out.add(it.text) }
            node.config.getOrElseNullable(SemanticsProperties.ContentDescription) { null }?.forEach { out.add(it) }
            node.children.forEach { walk(it) }
        }
        walk(composeRule.onRoot(useUnmergedTree = true).fetchSemanticsNode())
        return out
    }

    private fun assertNoRawEnumsRendered() {
        val texts = collectAllSemanticsText()
        for (text in texts) {
            for (token in rawEnumTokens) {
                assertFalse("Rendered UI leaked raw enum $token in '$text'", Regex("\\b$token\\b").containsMatchIn(text))
            }
        }
    }

    private fun assertTagContainsText(tag: String, text: String) {
        composeRule.onNodeWithTag(tag, useUnmergedTree = true).assertExists()
        composeRule.onNode(
            matcher = hasText(text, substring = true) and hasAnyAncestor(hasTestTag(tag)),
            useUnmergedTree = true,
        ).assertExists()
    }

    @Test
    fun e5_bothShiftCards_hindi320dp13x_displaysChipsTimesAndSelectsShift() {
        var selected: BusShift? = null
        val state = baseV11State(
            childShift = BusShift.BOTH,
            morning = ChildBusStatus("20261217", BusBoardingStatus.BOARDED, boardedAtMs = istMs(7, 32)),
            evening = ChildBusStatus("20261217", BusBoardingStatus.DROPPED, droppedAtMs = istMs(14, 18)),
        )
        renderScreen(state, isHindi = true, fontScale = 1.3f, widthDp = 320) { selected = it }

        composeRule.onNodeWithTag("bus_sheet_list").performScrollToNode(hasTestTag("bus_boarding_shift_card"))
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("bus_shift_card_morning").assertExists()
        composeRule.onNodeWithText("सुबह पिकअप", useUnmergedTree = true).assertExists()
        assertTagContainsText("bus_shift_chip_morning", "बस में बैठे")
        composeRule.onNodeWithText("07:32", useUnmergedTree = true).assertExists()

        composeRule.onNodeWithTag("bus_shift_card_evening").assertExists()
        composeRule.onNodeWithText("शाम ड्रॉप", useUnmergedTree = true).assertExists()
        assertTagContainsText("bus_shift_chip_evening", "उतरे")
        composeRule.onNodeWithText("14:18", useUnmergedTree = true).assertExists()

        composeRule.onNodeWithTag("bus_shift_card_evening").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(BusShift.EVENING, selected)
        assertNoRawEnumsRendered()
    }

    @Test
    fun e5_singleShiftCards_showOnlyAssignedShift_andAbsentAndWaitingChips() {
        val morningOnly = baseV11State(
            childShift = BusShift.MORNING,
            morning = ChildBusStatus("20261217", BusBoardingStatus.ABSENT),
            evening = null,
        )
        renderScreen(morningOnly, isHindi = true, fontScale = 1.3f, widthDp = 320)
        composeRule.onNodeWithTag("bus_sheet_list").performScrollToNode(hasTestTag("bus_boarding_shift_card"))
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("bus_shift_card_morning").assertExists()
        assertTagContainsText("bus_shift_chip_morning", "अनुपस्थित")
        composeRule.onNodeWithTag("bus_shift_card_evening").assertDoesNotExist()
        assertNoRawEnumsRendered()
    }

    @Test
    fun e5_eveningOnlyShift_andWaitingLabel() {
        val eveningOnly = baseV11State(
            childShift = BusShift.EVENING,
            morning = null,
            evening = ChildBusStatus("20261217", BusBoardingStatus.WAITING),
        )
        renderScreen(eveningOnly, isHindi = true, fontScale = 1.3f, widthDp = 320)
        composeRule.onNodeWithTag("bus_sheet_list").performScrollToNode(hasTestTag("bus_boarding_shift_card"))
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("bus_shift_card_evening").assertExists()
        assertTagContainsText("bus_shift_chip_evening", "बस की प्रतीक्षा")
        composeRule.onNodeWithTag("bus_shift_card_morning").assertDoesNotExist()
    }

    @Test
    fun e5_delayedTrafficBanner_andNoRawEnum() {
        val state = baseV11State(
            liveState = BusLiveState.Live(
                sampleSnapshot(statusCode = BusLiveStatusCode.DELAYED, statusNoteCode = BusLiveStatusNoteCode.TRAFFIC),
                BusEtaEstimate(minutes = 12),
                ageMinutes = 1,
            ),
        )
        renderScreen(state, isHindi = true, fontScale = 1.3f, widthDp = 320)
        composeRule.onNodeWithTag("bus_live_status_banner").assertIsDisplayed()
        composeRule.onNodeWithText("बस देरी से चल रही है").assertExists()
        composeRule.onNodeWithText("कारण: रास्ते में ट्रैफ़िक जाम").assertExists()
        assertNoRawEnumsRendered()
    }

    @Test
    fun e5_breakdownEngineBanner_withReduceMotion() {
        val state = baseV11State(
            liveState = BusLiveState.Live(
                sampleSnapshot(statusCode = BusLiveStatusCode.BREAKDOWN, statusNoteCode = BusLiveStatusNoteCode.ENGINE),
                BusEtaEstimate(minutes = 20),
                ageMinutes = 2,
            ),
        )
        renderScreen(state, isHindi = true, reduceMotion = true)
        composeRule.onNodeWithTag("bus_live_status_banner").assertIsDisplayed()
        composeRule.onNodeWithText("बस में तकनीकी समस्या").assertExists()
        composeRule.onNodeWithText("कारण: इंजन की समस्या").assertExists()
        assertNoRawEnumsRendered()
    }

    @Test
    fun e5_arrivedBanner_displayed() {
        val state = baseV11State(
            liveState = BusLiveState.Live(
                sampleSnapshot(statusCode = BusLiveStatusCode.ARRIVED),
                BusEtaEstimate(minutes = 0, arrivingNow = true),
                ageMinutes = 0,
            ),
        )
        renderScreen(state, isHindi = true)
        composeRule.onNodeWithTag("bus_live_status_banner").assertIsDisplayed()
        composeRule.onNodeWithText("बस पहुँच गई है").assertExists()
        assertNoRawEnumsRendered()
    }

    @Test
    fun e5_runningLegacyAndStale_showNoBanner() {
        val staleState = baseV11State(
            liveState = BusLiveState.Stale(
                sampleSnapshot(statusCode = BusLiveStatusCode.BREAKDOWN, statusNoteCode = BusLiveStatusNoteCode.TYRE),
                BusEtaEstimate(minutes = 15),
                ageMinutes = 14,
            ),
        )
        renderScreen(staleState, isHindi = true)
        composeRule.onNodeWithTag("bus_live_status_banner").assertDoesNotExist()
        composeRule.onNodeWithTag("bus_live_ended_badge").assertDoesNotExist()
    }

    @Test
    fun e5_runningAndLegacyDoc_showNoBanner() {
        val runningState = baseV11State(
            liveState = BusLiveState.Live(
                sampleSnapshot(statusCode = BusLiveStatusCode.RUNNING),
                BusEtaEstimate(minutes = 5),
                ageMinutes = 1,
            ),
        )
        renderScreen(runningState, isHindi = true)
        composeRule.onNodeWithTag("bus_live_status_banner").assertDoesNotExist()
    }

    @Test
    fun e5_endedStatusCode_showsEndedBadgeAndHidesLiveCoordMapsButton() {
        val liveCoord = BusLatLng(28.615, 77.210)
        val state = baseV11State(
            liveState = BusLiveState.Live(
                sampleSnapshot(statusCode = BusLiveStatusCode.ENDED, withCoords = true),
                BusEtaEstimate(minutes = 0),
                ageMinutes = 1,
            ),
            googleMapsTarget = liveCoord,
        )
        renderScreen(state, isHindi = true)
        assertTagContainsText("bus_live_ended_badge", "यात्रा पूरी")
        composeRule.onNodeWithTag("bus_live_status_banner").assertDoesNotExist()
        composeRule.onNodeWithTag("bus_open_maps_button").assertDoesNotExist()
        assertNoRawEnumsRendered()
    }

    @Test
    fun e5_flagOff_preservesLegacyUiWithNoShiftCardsOrBanner() {
        val state = baseV11State(
            liveState = BusLiveState.Live(
                sampleSnapshot(statusCode = BusLiveStatusCode.BREAKDOWN, statusNoteCode = BusLiveStatusNoteCode.TYRE),
                BusEtaEstimate(minutes = 6),
                ageMinutes = 1,
            ),
            contractV11Enabled = false,
        )
        renderScreen(state, isHindi = true)
        composeRule.onNodeWithTag("bus_live_status_banner").assertDoesNotExist()
        composeRule.onNodeWithTag("bus_live_ended_badge").assertDoesNotExist()
        composeRule.onNodeWithTag("bus_sheet_list").performScrollToNode(hasTestTag("bus_boarding_shift_card"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bus_shift_card_morning").assertDoesNotExist()
        composeRule.onNodeWithTag("bus_boarding_milestone_0").assertExists()
    }

    @Test
    fun e5_englishLocale_rendersSingleLanguageLabels() {
        val state = baseV11State(
            liveState = BusLiveState.Live(
                sampleSnapshot(statusCode = BusLiveStatusCode.DELAYED, statusNoteCode = BusLiveStatusNoteCode.OTHER),
                BusEtaEstimate(minutes = 8),
                ageMinutes = 1,
            ),
            childShift = BusShift.BOTH,
            morning = ChildBusStatus("20261217", BusBoardingStatus.WAITING),
            evening = ChildBusStatus("20261217", BusBoardingStatus.ABSENT),
        )
        renderScreen(state, isHindi = false, fontScale = 1.0f, widthDp = 411)
        composeRule.onNodeWithText("Bus is delayed").assertIsDisplayed()
        composeRule.onNodeWithText("Reason: Other route delay").assertIsDisplayed()
        composeRule.onNodeWithTag("bus_sheet_list").performScrollToNode(hasTestTag("bus_boarding_shift_card"))
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Morning pickup").assertExists()
        composeRule.onNodeWithText("Evening drop").assertExists()
        composeRule.onNodeWithText("Waiting for bus").assertExists()
        composeRule.onNodeWithText("Absent").assertExists()
        assertNoRawEnumsRendered()
    }
}
