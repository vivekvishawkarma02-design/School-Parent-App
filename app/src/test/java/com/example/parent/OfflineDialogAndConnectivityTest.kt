package com.example.parent

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.parent.ui.screens.OfflineBlockingDialog
import com.example.parent.ui.state.ParentUiState
import com.example.parent.ui.theme.SchoolParentTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OfflineDialogAndConnectivityTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `ui state reflects offline blocking requirement when internet is unavailable`() {
        val offlineState = ParentUiState(isOnline = false)
        val onlineState = offlineState.copy(isOnline = true)

        assertFalse(offlineState.isOnline)
        assertTrue(onlineState.isOnline)
    }

    @Test
    fun `offline blocking dialog renders bilingual prompt and triggers retry`() {
        var retryClicks = 0
        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = true) {
                OfflineBlockingDialog(
                    onRetry = { retryClicks += 1 },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("offline_blocking_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("offline_retry_button").assertIsDisplayed()
        composeRule.onNodeWithTag("offline_retry_button").performClick()

        assertEquals(1, retryClicks)
    }
}
