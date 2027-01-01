package com.example.parent.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FactCheck
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Feedback
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.parent.BuildConfig
import com.example.parent.R
import com.example.parent.ads.DebugConsentGeography
import com.example.parent.auth.AuthUser
import com.example.parent.data.LegalSupportConfig
import com.example.parent.data.ParentSuiteLocalPrefs
import com.example.parent.data.ParentUiPattern
import com.example.parent.model.AppLanguage
import com.example.parent.model.AppLockGraceDelay
import com.example.parent.model.ChildSummary
import com.example.parent.model.DebugDataSourceOverride
import com.example.parent.model.DemoDataMode
import com.example.parent.model.ParentFeedbackCategory
import com.example.parent.model.ThemeMode
import com.example.parent.ui.design.AppAvatar
import com.example.parent.ui.design.ConfirmDialog
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.DestructiveButton
import com.example.parent.ui.design.InfoCard
import com.example.parent.ui.design.ListItemRow
import com.example.parent.ui.design.OfflineBanner
import com.example.parent.ui.design.SecondaryButton
import com.example.parent.ui.design.SectionHeader
import com.example.parent.ui.theme.AppTopHeader
import com.example.parent.ui.theme.rememberScrollBottomPadding
import com.example.parent.ui.theme.systemBottomInsetPaddingIfNotConsumed
import com.example.parent.ui.theme.systemHorizontalCutoutPaddingIfNotConsumed
import com.example.parent.model.i18n.parentUiStr

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileSettingsScreen(
    user: AuthUser?,
    children: List<ChildSummary>,
    language: AppLanguage,
    themeMode: ThemeMode,
    isHindi: Boolean,
    onBack: () -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onSignOut: () -> Unit,
    onOpenDeleteRequest: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onOpenTerms: () -> Unit,
    modifier: Modifier = Modifier,
    isDebugBuild: Boolean = false,
    demoDataMode: DemoDataMode = DemoDataMode.NORMAL,
    onDemoDataModeChange: (DemoDataMode) -> Unit = {},
    isPrivacyOptionsRequired: Boolean = false,
    onOpenAdPrivacyOptions: () -> Unit = {},
    debugConsentGeography: DebugConsentGeography = DebugConsentGeography.DISABLED,
    onDebugConsentGeographyChange: (DebugConsentGeography) -> Unit = {},
    appLockEnabled: Boolean = false,
    appLockGraceDelay: AppLockGraceDelay = AppLockGraceDelay.SECONDS_30,
    appLockEnrollmentHelpVisible: Boolean = false,
    onAppLockToggle: (Boolean) -> Unit = {},
    onAppLockGraceDelayChange: (AppLockGraceDelay) -> Unit = {},
    crashReportsEnabled: Boolean = BuildConfig.CRASHLYTICS_ENABLED_BY_DEFAULT,
    onCrashReportsToggle: (Boolean) -> Unit = {},
    onDebugTestCrash: () -> Unit = {},
    isDemoSession: Boolean = true,
    isUsingFirestore: Boolean = false,
    onOpenAddChildDialog: () -> Unit = {},
    onRemoveChildAccess: (ChildSummary) -> Unit = {},
    selfUnlinkSupported: Boolean = true,
    debugDataSourceOverride: DebugDataSourceOverride = DebugDataSourceOverride.AUTO,
    onDebugDataSourceOverrideChange: (DebugDataSourceOverride) -> Unit = {},
    onOpenLinkCheck: () -> Unit = {},
    legalSupportConfig: LegalSupportConfig = LegalSupportConfig(),
    onOpenLicenses: () -> Unit = {},
    onShowExternalLinkError: () -> Unit = {},
    selectedChildIndex: Int = 0,
    onSelectChild: ((Int) -> Unit)? = null,
    vibrationEnabled: Boolean = true,
    onVibrationToggle: (Boolean) -> Unit = {},
    onOpenReportProblem: () -> Unit = {},
    onOpenUserProfile: (() -> Unit)? = null,
    isOffline: Boolean = false,
    onRetrySync: () -> Unit = {},
) {
    BackHandler(onBack = onBack)
    val bottomPadding = rememberScrollBottomPadding(extraGap = DesignTokens.Spacing.md)
    var showDebugCrashConfirm by remember { mutableStateOf(false) }
    var showFeedbackDesk by remember { mutableStateOf(false) }
    val activeOrgId = children.getOrNull(selectedChildIndex)?.child?.orgId.orEmpty()
    val profileContext = LocalContext.current
    var syncedPolicy by remember(activeOrgId) {
        mutableStateOf(com.example.parent.data.ParentSyncedSuitePolicy())
    }
    androidx.compose.runtime.LaunchedEffect(activeOrgId, isOffline) {
        if (activeOrgId.isNotBlank() && !isOffline) {
            com.example.parent.data.ParentSuiteCloudSync.fetchSuitePolicy(profileContext, activeOrgId).onSuccess {
                syncedPolicy = it
            }
        }
    }

    val safePrivacyUrl = LegalSupportConfig.sanitizeLegalUrl(legalSupportConfig.privacyPolicyUrl)
    val safeTermsUrl = LegalSupportConfig.sanitizeLegalUrl(legalSupportConfig.termsUrl)
    val safeSupportEmail = LegalSupportConfig.sanitizeSupportEmail(legalSupportConfig.supportEmail)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .systemHorizontalCutoutPaddingIfNotConsumed()
            .systemBottomInsetPaddingIfNotConsumed()
            .testTag("profile_settings_list"),
        contentPadding = PaddingValues(
            start = DesignTokens.Spacing.screenMargin,
            end = DesignTokens.Spacing.screenMargin,
            top = DesignTokens.Spacing.sm,
            bottom = bottomPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm),
    ) {
        item(key = "profile_header") {
            AppTopHeader(
                title = stringResource(R.string.profile_title),
                titleStyle = MaterialTheme.typography.titleLarge,
                onBackClick = onBack,
                backButtonTestTag = "profile_back_button",
                showDemoBadge = isDemoSession,
                applySystemTopInsets = true,
                headerTestTag = "profile_header",
                horizontalPadding = 0.dp,
                topSpacingAfterInset = 0.dp,
                bottomSpacing = 0.dp,
            )
        }

        if (isOffline) {
            item(key = "profile_offline_banner") {
                OfflineBanner(isOffline = true, onRetry = onRetrySync)
            }
        }

        // 1. Child & account
        item(key = "profile_children_heading") {
            SectionHeader(
                title = stringResource(R.string.profile_children_section),
                testTag = "profile_children_section",
            )
        }

        item(key = "profile_account_and_children_card") {
            InfoCard(elevated = true) {
                if (user != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm),
                    ) {
                        AppAvatar(
                            name = user.displayName,
                            photoUrl = null,
                            contentDescription = user.displayName,
                            size = 44.dp,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = user.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("profile_user_name"),
                            )
                            Text(
                                text = user.email,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("profile_user_email"),
                            )
                        }
                        if (onOpenUserProfile != null) {
                            SecondaryButton(
                                text = parentUiStr(isHindi, "बदलें", "Edit"),
                                onClick = onOpenUserProfile,
                                testTag = "profile_edit_personal_btn",
                            )
                        }
                    }
                    if (children.isNotEmpty() || isUsingFirestore || isDemoSession) {
                        Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
                    }
                }

                children.forEachIndexed { index, summary ->
                    ProfileChildRowItem(
                        summary = summary,
                        isSelected = index == selectedChildIndex,
                        isHindi = isHindi,
                        isDemoSession = isDemoSession,
                        isUsingFirestore = isUsingFirestore,
                        selfUnlinkSupported = selfUnlinkSupported,
                        onSelect = if (onSelectChild != null) ({ onSelectChild(index) }) else null,
                        onRemoveChildAccess = onRemoveChildAccess,
                    )
                    if (index < children.lastIndex) {
                        HorizontalDivider()
                    }
                }

                if (isUsingFirestore || isDemoSession) {
                    Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))
                    SecondaryButton(
                        text = stringResource(R.string.add_child_button),
                        icon = Icons.Rounded.Add,
                        onClick = onOpenAddChildDialog,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "profile_add_child_button",
                    )
                }
            }
        }

        // 2. Preferences (Language switcher lives ONLY here)
        item(key = "profile_preferences_heading") {
            SectionHeader(
                title = stringResource(R.string.profile_preferences_section),
                testTag = "profile_preferences_section",
            )
        }

        item(key = "profile_preferences_card") {
            InfoCard {
                val langContext = LocalContext.current
                var selectedRegionalCode by androidx.compose.runtime.remember {
                    androidx.compose.runtime.mutableStateOf(
                        ParentSuiteLocalPrefs.getRegionalLanguageCode(langContext)
                            .let { if (it == "en" && language == AppLanguage.HINDI) "hi" else it }
                    )
                }
                Text(
                    text = stringResource(R.string.language_label),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                ) {
                    com.example.parent.model.ParentRegionalLanguageRegistry.featuredLanguages.forEach { option ->
                        val isSel = selectedRegionalCode == option.code
                        val chipTag = when (option.code) {
                            "hi" -> "lang_hindi_chip"
                            "en" -> "lang_english_chip"
                            else -> "lang_${option.code}_chip"
                        }
                        FilterChip(
                            selected = isSel,
                            onClick = {
                                selectedRegionalCode = option.code
                                ParentSuiteLocalPrefs.setRegionalLanguageCode(langContext, option.code)
                                if (option.code == "hi") {
                                    onLanguageChange(AppLanguage.HINDI)
                                } else {
                                    onLanguageChange(AppLanguage.ENGLISH)
                                }
                            },
                            label = {
                                Text(
                                    text = option.nativeLabel,
                                    maxLines = 2,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .widthIn(min = 48.dp, max = 260.dp)
                                .minimumInteractiveComponentSize()
                                .testTag(chipTag),
                        )
                    }
                }
                Text(
                    text = com.example.parent.model.ParentRegionalLanguageRegistry.greetingFor(selectedRegionalCode),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )

                HorizontalDivider()
                Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))

                Text(
                    text = stringResource(R.string.theme_label),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                ) {
                    FilterChip(
                        selected = themeMode == ThemeMode.SYSTEM,
                        onClick = { onThemeChange(ThemeMode.SYSTEM) },
                        label = {
                            Text(
                                text = stringResource(R.string.theme_system),
                                maxLines = 2,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                        },
                        modifier = Modifier.heightIn(min = 48.dp).widthIn(min = 48.dp, max = 260.dp).minimumInteractiveComponentSize().testTag("theme_system_chip"),
                    )
                    FilterChip(
                        selected = themeMode == ThemeMode.LIGHT,
                        onClick = { onThemeChange(ThemeMode.LIGHT) },
                        label = {
                            Text(
                                text = stringResource(R.string.theme_light),
                                maxLines = 2,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                        },
                        modifier = Modifier.heightIn(min = 48.dp).widthIn(min = 48.dp, max = 260.dp).minimumInteractiveComponentSize().testTag("theme_light_chip"),
                    )
                    FilterChip(
                        selected = themeMode == ThemeMode.DARK,
                        onClick = { onThemeChange(ThemeMode.DARK) },
                        label = {
                            Text(
                                text = stringResource(R.string.theme_dark),
                                maxLines = 2,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                        },
                        modifier = Modifier.heightIn(min = 48.dp).widthIn(min = 48.dp, max = 260.dp).minimumInteractiveComponentSize().testTag("theme_dark_chip"),
                    )
                }
            }
        }

        item(key = "profile_style_and_alerts_card") {
            InfoCard {
                val context = LocalContext.current
                val currentPattern by ParentSuiteLocalPrefs.rememberParentUiPattern(context)
                var isPatternOverridden by androidx.compose.runtime.remember {
                    androidx.compose.runtime.mutableStateOf(ParentSuiteLocalPrefs.isUiPatternOverridden(context))
                }
                Text(
                    text = parentUiStr(isHindi, "सूट UI स्टाइल पैटर्न", "Suite UI Pattern"),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                ) {
                    FilterChip(
                        selected = !isPatternOverridden,
                        onClick = {
                            ParentSuiteLocalPrefs.clearUiPatternOverride(context)
                            isPatternOverridden = false
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.parent_ui_pattern_follow_school),
                                maxLines = 2,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .widthIn(min = 48.dp, max = 260.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("parent_ui_pattern_follow_school"),
                    )
                    ParentUiPattern.flagshipPatterns.forEach { pattern ->
                        FilterChip(
                            selected = isPatternOverridden && currentPattern == pattern,
                            onClick = {
                                ParentSuiteLocalPrefs.setParentUiPatternOverride(context, pattern)
                                isPatternOverridden = true
                            },
                            label = {
                                Text(
                                    text = parentUiStr(isHindi, pattern.labelHi, pattern.labelEn),
                                    maxLines = 2,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .widthIn(min = 48.dp, max = 260.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("parent_ui_pattern_${pattern.wireValue}"),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
                Text(
                    text = parentUiStr(isHindi, currentPattern.subtitleHi, currentPattern.subtitleEn),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
                com.example.parent.ui.theme.ParentPatternMiniMockup(
                    pattern = currentPattern,
                    darkMode = com.example.parent.ui.theme.LocalGlassColors.current.isDark,
                    isHindi = isHindi,
                )
            }
        }

        // Institution Mode grouped alongside Appearance & Language
        item(key = "profile_institution_mode_card") {
            ParentInstitutionModeSelectorCard(
                children = children,
                isHindi = isHindi,
                showGroupingSummary = false,
            )
        }

        // 2B. Alerts & Haptics
        item(key = "profile_alerts_heading") {
            SectionHeader(
                title = parentUiStr(isHindi, "अलर्ट व हैप्टिक्स", "Alerts & Haptics"),
                testTag = "profile_alerts_heading",
            )
        }
        item(key = "profile_alerts_card") {
            InfoCard {
                val vibrationCd = stringResource(R.string.vibration_feedback_title)
                ListItemRow(
                    title = stringResource(R.string.vibration_feedback_title),
                    subtitle = stringResource(R.string.vibration_feedback_subtitle),
                    leadingIcon = Icons.Rounded.Vibration,
                    trailing = {
                        Switch(
                            checked = vibrationEnabled,
                            onCheckedChange = onVibrationToggle,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .semantics { contentDescription = vibrationCd }
                                .testTag("vibration_feedback_switch"),
                        )
                    },
                )
                HorizontalDivider()
                val notificationsCd = stringResource(R.string.notifications_label)
                ListItemRow(
                    title = stringResource(R.string.notifications_label),
                    subtitle = stringResource(R.string.notifications_coming_soon),
                    leadingIcon = Icons.Rounded.NotificationsNone,
                    leadingTint = MaterialTheme.colorScheme.onSurfaceVariant,
                    trailing = {
                        Switch(
                            checked = false,
                            onCheckedChange = {},
                            enabled = false,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .semantics { contentDescription = notificationsCd }
                                .testTag("notifications_disabled_switch"),
                        )
                    },
                )
            }
        }

        // 3. Security & Privacy
        item(key = "privacy_security_heading") {
            SectionHeader(
                title = stringResource(R.string.privacy_security_section),
                testTag = "privacy_security_heading",
            )
        }
        item(key = "privacy_security_card") {
            ProfileSecurityCard(
                appLockEnabled = appLockEnabled,
                appLockGraceDelay = appLockGraceDelay,
                appLockEnrollmentHelpVisible = appLockEnrollmentHelpVisible,
                onAppLockToggle = onAppLockToggle,
                onAppLockGraceDelayChange = onAppLockGraceDelayChange,
                crashReportsEnabled = crashReportsEnabled,
                onCrashReportsToggle = onCrashReportsToggle,
            )
        }
        item(key = "privacy_dpdp_notice_card") {
            InfoCard(testTag = "privacy_dpdp_notice_card") {
                Text(
                    text = com.example.parent.util.ParentApaarAndGateHelper.formatDigitalConsentNotice(
                        studentName = children.firstOrNull()?.child?.let { if (isHindi) it.nameHi.ifBlank { it.nameEn } else it.nameEn.ifBlank { it.nameHi } }?.ifBlank { "your child" } ?: "your child",
                        isHindi = isHindi,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // 4. Checks
        item(key = "profile_checks_heading") {
            SectionHeader(
                title = stringResource(R.string.profile_checks_section),
                testTag = "profile_checks_heading",
            )
        }
        item(key = "profile_checks_card") {
            InfoCard {
                ListItemRow(
                    title = stringResource(R.string.profile_link_check_title),
                    subtitle = stringResource(R.string.profile_link_check_subtitle),
                    leadingIcon = Icons.AutoMirrored.Rounded.FactCheck,
                    onClick = onOpenLinkCheck,
                    testTag = "profile_link_check_button",
                )
            }
        }

        // 5. Help & Legal (Support email lives ONLY here)
        item(key = "profile_help_heading") {
            SectionHeader(
                title = stringResource(R.string.profile_help_section),
                testTag = "profile_help_heading",
            )
        }
        item(key = "profile_support_chatbot_card") {
            var showSupportChatbot by remember { mutableStateOf(false) }
            Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)) {
                InfoCard(testTag = "profile_support_chatbot_toggle_card") {
                    ListItemRow(
                        title = parentUiStr(isHindi, "सहायता चैटबॉट", "Help Assistant (FAQ)"),
                        subtitle = if (showSupportChatbot) {
                            parentUiStr(isHindi, "बंद करने के लिए टैप करें", "Tap to hide assistant")
                        } else {
                            parentUiStr(isHindi, "फ़ीस, बस, लॉगिन व लिंक कोड से जुड़े सवाल पूछें", "Ask about fees, bus, login or link codes")
                        },
                        leadingIcon = Icons.Rounded.SupportAgent,
                        onClick = { showSupportChatbot = !showSupportChatbot },
                        testTag = "profile_support_chatbot_toggle_button",
                    )
                }
                if (showSupportChatbot) {
                    com.example.parent.ui.components.ParentSupportChatbotCard(
                        isHindi = isHindi,
                    )
                }
            }
        }
        item(key = "profile_feedback_desk_card") {
            InfoCard(testTag = "profile_feedback_desk_card") {
                ListItemRow(
                    title = parentUiStr(isHindi, "स्कूल फ़ीडबैक व अवकाश डेस्क", "Feedback, Leave & School Desk"),
                    subtitle = parentUiStr(isHindi, "अवकाश अनुरोध, प्रश्न व स्कूल उत्तर ट्रैक करें", "Send leave requests, queries and track school replies"),
                    leadingIcon = Icons.Rounded.NotificationsNone,
                    onClick = { showFeedbackDesk = true },
                    testTag = "profile_open_feedback_desk_button",
                )
            }
        }
        item(key = "profile_report_problem_card") {
            InfoCard(testTag = "profile_report_problem_card") {
                ListItemRow(
                    title = stringResource(R.string.report_problem_title),
                    subtitle = stringResource(R.string.report_problem_subtitle),
                    leadingIcon = Icons.Rounded.Feedback,
                    onClick = onOpenReportProblem,
                    testTag = "profile_report_problem_button",
                )
            }
        }
        item(key = "profile_help_card") {
            InfoCard(testTag = "profile_help_card") {
                SupportContactRow(
                    supportEmail = safeSupportEmail,
                    onLaunchFailed = onShowExternalLinkError,
                )
                if (safePrivacyUrl.isNotBlank()) {
                    HorizontalDivider()
                    ListItemRow(
                        title = stringResource(R.string.privacy_policy_link),
                        leadingIcon = Icons.Rounded.Policy,
                        onClick = onOpenPrivacyPolicy,
                        testTag = "privacy_link_button",
                    )
                }
                if (safeTermsUrl.isNotBlank()) {
                    HorizontalDivider()
                    ListItemRow(
                        title = stringResource(R.string.terms_link),
                        leadingIcon = Icons.Rounded.Description,
                        onClick = onOpenTerms,
                        testTag = "terms_link_button",
                    )
                }
                HorizontalDivider()
                Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))
                Text(
                    text = stringResource(R.string.add_child_faq_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(DesignTokens.Spacing.xxs))
                Text(
                    text = stringResource(R.string.add_child_faq_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("profile_add_child_faq_body"),
                )
                Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))
                HorizontalDivider()
                OpenSourceLicensesRow(onClick = onOpenLicenses)
            }
        }
        if (isPrivacyOptionsRequired) {
            item(key = "profile_ad_privacy_card") {
                InfoCard(testTag = "profile_ad_privacy_card") {
                    ListItemRow(
                        title = stringResource(R.string.ad_privacy_options_button),
                        leadingIcon = Icons.Rounded.PrivacyTip,
                        onClick = onOpenAdPrivacyOptions,
                        testTag = "ad_privacy_options_button",
                    )
                }
            }
        }

        item(key = "about_app_card") {
            InfoCard(testTag = "about_app_card") {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(
                                R.string.app_version_format,
                                BuildConfig.VERSION_NAME,
                                BuildConfig.VERSION_CODE,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(R.string.school_data_disclaimer),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // 6. Data
        item(key = "profile_data_heading") {
            SectionHeader(
                title = stringResource(R.string.profile_data_section),
                testTag = "profile_data_heading",
            )
        }
        item(key = "profile_data_card") {
            InfoCard {
                ListItemRow(
                    title = stringResource(R.string.delete_account_button),
                    subtitle = stringResource(R.string.profile_delete_account_subtitle),
                    leadingIcon = Icons.Rounded.DeleteOutline,
                    leadingTint = MaterialTheme.colorScheme.error,
                    titleColor = MaterialTheme.colorScheme.error,
                    onClick = onOpenDeleteRequest,
                    testTag = "delete_account_button",
                )
            }
        }

        // 7. Sign out
        item(key = "profile_sign_out") {
            DestructiveButton(
                text = stringResource(R.string.sign_out_button),
                icon = Icons.AutoMirrored.Rounded.Logout,
                filled = false,
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth(),
                testTag = "sign_out_button",
            )
        }

        // 8. Developer (debug only)
        if (isDebugBuild) {
            item(key = "profile_dev_heading") {
                SectionHeader(title = stringResource(R.string.developer_section_title))
            }
            item(key = "profile_dev_card") {
                ProfileDeveloperCard(
                    demoDataMode = demoDataMode,
                    onDemoDataModeChange = onDemoDataModeChange,
                    debugDataSourceOverride = debugDataSourceOverride,
                    onDebugDataSourceOverrideChange = onDebugDataSourceOverrideChange,
                    debugConsentGeography = debugConsentGeography,
                    onDebugConsentGeographyChange = onDebugConsentGeographyChange,
                    onRequestTestCrash = { showDebugCrashConfirm = true },
                )
            }
        }
    }

    if (showDebugCrashConfirm && isDebugBuild) {
        ConfirmDialog(
            title = stringResource(R.string.dev_test_crash_confirm_title),
            message = stringResource(R.string.dev_test_crash_confirm_message),
            confirmLabel = stringResource(R.string.dev_test_crash_confirm_cta),
            isDestructive = true,
            onConfirm = onDebugTestCrash,
            onDismiss = { showDebugCrashConfirm = false },
            confirmTestTag = "debug_test_crash_confirm_button",
        )
    }

    if (showFeedbackDesk) {
        val activeChild = children.getOrNull(selectedChildIndex) ?: children.firstOrNull()
        ParentFeedbackModalSheet(
            summary = activeChild,
            isHindi = isHindi,
            initialCategory = ParentFeedbackCategory.ACADEMIC,
            onDismiss = { showFeedbackDesk = false },
        )
    }
}
