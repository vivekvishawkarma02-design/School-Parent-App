package com.example.parent

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.parent.auth.AuthUser
import com.example.parent.data.AccountDeletionErrorKind
import com.example.parent.data.AccountDeletionPhase
import com.example.parent.data.AccountDeletionUiState
import com.example.parent.data.LegalSupportConfig
import com.example.parent.model.AppLanguage
import com.example.parent.model.ThemeMode
import com.example.parent.ui.screens.InfoPlaceholderScreen
import com.example.parent.ui.screens.InfoPlaceholderType
import com.example.parent.ui.screens.OpenSourceLicensesScreen
import com.example.parent.ui.screens.ProfileSettingsScreen
import com.example.parent.ui.theme.SchoolParentTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en")
class PlayPolicyAccessibilityUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `privacy screen shows calm not-set notice when url blank and external button when configured`() {
        composeRule.setContent {
            SchoolParentTheme(darkTheme = false) {
                InfoPlaceholderScreen(
                    type = InfoPlaceholderType.PRIVACY_POLICY,
                    onBack = {},
                    isDemoSession = false,
                    legalSupportConfig = LegalSupportConfig(privacyPolicyUrl = "", termsUrl = "", supportEmail = ""),
                )
            }
        }

        composeRule.onNodeWithTag("legal_link_not_set_box").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Link not set yet").assertIsDisplayed()
    }

    @Test
    fun `privacy screen shows online link button when https url is configured`() {
        composeRule.setContent {
            SchoolParentTheme(darkTheme = false) {
                InfoPlaceholderScreen(
                    type = InfoPlaceholderType.PRIVACY_POLICY,
                    onBack = {},
                    isDemoSession = false,
                    legalSupportConfig = LegalSupportConfig(
                        privacyPolicyUrl = "https://example.org/privacy",
                        termsUrl = "https://example.org/terms",
                        supportEmail = "help@example.org",
                    ),
                )
            }
        }

        composeRule.onNodeWithTag("legal_external_url_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `profile settings shows support email fallback and opens open-source licenses with min 48dp touch targets`() {
        var licensesClicked = false
        composeRule.setContent {
            SchoolParentTheme(darkTheme = true) {
                ProfileSettingsScreen(
                    user = AuthUser("u1", "Parent", "parent@example.com", false),
                    children = emptyList(),
                    language = AppLanguage.ENGLISH,
                    themeMode = ThemeMode.DARK,
                    isHindi = false,
                    onBack = {},
                    onLanguageChange = {},
                    onThemeChange = {},
                    onSignOut = {},
                    onOpenDeleteRequest = {},
                    onOpenPrivacyPolicy = {},
                    onOpenTerms = {},
                    isDemoSession = false,
                    legalSupportConfig = LegalSupportConfig(supportEmail = ""),
                    onOpenLicenses = { licensesClicked = true },
                )
            }
        }

        composeRule.onNodeWithTag("profile_settings_list")
            .performScrollToNode(hasTestTag("support_contact_button"))
        composeRule.onNodeWithTag("support_contact_button").assertIsDisplayed()
        composeRule.onNodeWithTag("support_contact_value", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Support email not set yet").assertIsDisplayed()

        composeRule.onNodeWithTag("profile_settings_list")
            .performScrollToNode(hasTestTag("open_source_licenses_button"))
        composeRule.onNodeWithTag("open_source_licenses_button")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertTrue(licensesClicked)
    }

    @Test
    fun `profile hides blank external privacy and terms rows while keeping in-app account deletion visible`() {
        var deleteClicked = false
        composeRule.setContent {
            SchoolParentTheme(darkTheme = false) {
                ProfileSettingsScreen(
                    user = AuthUser("u1", "Parent", "parent@example.com", false),
                    children = emptyList(),
                    language = AppLanguage.ENGLISH,
                    themeMode = ThemeMode.LIGHT,
                    isHindi = false,
                    onBack = {},
                    onLanguageChange = {},
                    onThemeChange = {},
                    onSignOut = {},
                    onOpenDeleteRequest = { deleteClicked = true },
                    onOpenPrivacyPolicy = {},
                    onOpenTerms = {},
                    isDemoSession = false,
                    legalSupportConfig = LegalSupportConfig(
                        privacyPolicyUrl = "",
                        termsUrl = "https://[YOUR_HOST_DOMAIN]/terms",
                        supportEmail = "",
                    ),
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("privacy_link_button").assertDoesNotExist()
        composeRule.onNodeWithTag("terms_link_button").assertDoesNotExist()

        composeRule.onNodeWithTag("profile_settings_list")
            .performScrollToNode(hasTestTag("delete_account_button"))
        composeRule.onNodeWithTag("delete_account_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertTrue(deleteClicked)
    }

    @Test
    fun `profile shows external privacy and terms rows automatically when valid https urls are configured`() {
        var privacyClicked = false
        var termsClicked = false
        composeRule.setContent {
            SchoolParentTheme(darkTheme = false) {
                ProfileSettingsScreen(
                    user = AuthUser("u1", "Parent", "parent@example.com", false),
                    children = emptyList(),
                    language = AppLanguage.ENGLISH,
                    themeMode = ThemeMode.LIGHT,
                    isHindi = false,
                    onBack = {},
                    onLanguageChange = {},
                    onThemeChange = {},
                    onSignOut = {},
                    onOpenDeleteRequest = {},
                    onOpenPrivacyPolicy = { privacyClicked = true },
                    onOpenTerms = { termsClicked = true },
                    isDemoSession = false,
                    legalSupportConfig = LegalSupportConfig(
                        privacyPolicyUrl = "https://example.org/privacy",
                        termsUrl = "https://example.org/terms",
                        supportEmail = "",
                    ),
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("profile_settings_list")
            .performScrollToNode(hasTestTag("privacy_link_button"))
        composeRule.onNodeWithTag("privacy_link_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertTrue(privacyClicked)

        composeRule.onNodeWithTag("profile_settings_list")
            .performScrollToNode(hasTestTag("terms_link_button"))
        composeRule.onNodeWithTag("terms_link_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertTrue(termsClicked)

        composeRule.onNodeWithTag("profile_settings_list")
            .performScrollToNode(hasTestTag("delete_account_button"))
        composeRule.onNodeWithTag("delete_account_button").assertIsDisplayed()
    }

    @Test
    fun `open source licenses screen renders library notices`() {
        composeRule.setContent {
            SchoolParentTheme(darkTheme = true) {
                OpenSourceLicensesScreen(
                    onBack = {},
                    isDemoSession = false,
                )
            }
        }

        composeRule.onNodeWithTag("licenses_header").assertIsDisplayed()
        composeRule.onNodeWithTag("licenses_intro_box").assertIsDisplayed()
        composeRule.onNodeWithText("AndroidX Jetpack Compose & Material 3").assertIsDisplayed()
    }

    @Test
    fun `account deletion confirmation dialog is readable at 320dp and 1_3x font scale in dark mode`() {
        var confirmClicked = false
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 1.3f),
            ) {
                SchoolParentTheme(darkTheme = true) {
                    Box(modifier = Modifier.width(320.dp)) {
                        InfoPlaceholderScreen(
                            type = InfoPlaceholderType.DELETE_ACCOUNT,
                            onBack = {},
                            isDemoSession = false,
                            deletionState = AccountDeletionUiState(
                                phase = AccountDeletionPhase.ERROR,
                                errorKind = AccountDeletionErrorKind.UNLINK_FAILED,
                            ),
                            onDeleteAccountConfirm = { confirmClicked = true },
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("delete_what_deleted_box").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("delete_what_stays_box").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("delete_status_banner").performScrollTo().assertIsDisplayed()

        // Button stays disabled until confirmation checkbox is checked
        composeRule.onNodeWithTag("delete_account_confirm_trigger")
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
            .assertIsNotEnabled()

        composeRule.onNodeWithTag("delete_confirm_checkbox").performScrollTo().performClick()
        composeRule.onNodeWithTag("delete_account_confirm_trigger")
            .assertIsEnabled()
            .performClick()

        composeRule.onNodeWithTag("delete_account_confirm_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("delete_account_dialog_cancel").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("delete_account_dialog_confirm")
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertTrue(confirmClicked)
    }

    @Test
    fun `account deletion success state displays completion card and done CTA`() {
        var doneClicked = false
        composeRule.setContent {
            SchoolParentTheme(darkTheme = false) {
                InfoPlaceholderScreen(
                    type = InfoPlaceholderType.DELETE_ACCOUNT,
                    onBack = {},
                    isDemoSession = false,
                    deletionState = AccountDeletionUiState(phase = AccountDeletionPhase.SUCCESS),
                    onFinishDeletion = { doneClicked = true },
                )
            }
        }

        composeRule.onNodeWithTag("delete_success_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("delete_done_sign_out_button")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertTrue(doneClicked)
    }
}
