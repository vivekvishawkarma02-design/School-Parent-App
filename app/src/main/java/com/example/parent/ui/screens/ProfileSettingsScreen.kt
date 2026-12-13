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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FactCheck
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.parent.BuildConfig
import com.example.parent.R
import com.example.parent.ads.DebugConsentGeography
import com.example.parent.auth.AuthUser
import com.example.parent.model.AppLanguage
import com.example.parent.model.AppLockGraceDelay
import com.example.parent.model.ChildEnrollmentStatus
import com.example.parent.model.ChildSummary
import com.example.parent.model.DebugDataSourceOverride
import com.example.parent.model.DemoDataMode
import com.example.parent.model.ThemeMode
import com.example.parent.ui.theme.AppTopHeader
import com.example.parent.ui.theme.ChildAvatarImage
import com.example.parent.ui.theme.DemoBadge
import com.example.parent.ui.theme.LiquidGlassCard
import com.example.parent.ui.theme.ParentDisplayFormatters
import com.example.parent.ui.theme.StatusChip
import com.example.parent.ui.theme.StatusMessageBox
import com.example.parent.ui.theme.StatusTone
import com.example.parent.ui.theme.rememberScrollBottomPadding
import com.example.parent.ui.theme.systemBottomInsetPaddingIfNotConsumed
import com.example.parent.ui.theme.systemHorizontalCutoutPaddingIfNotConsumed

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
    legalSupportConfig: com.example.parent.data.LegalSupportConfig = com.example.parent.data.LegalSupportConfig(),
    onOpenLicenses: () -> Unit = {},
    onShowExternalLinkError: () -> Unit = {},
) {
    BackHandler(onBack = onBack)
    val bottomPadding = rememberScrollBottomPadding()
    var showDebugCrashConfirm by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .systemHorizontalCutoutPaddingIfNotConsumed()
            .systemBottomInsetPaddingIfNotConsumed()
            .testTag("profile_settings_list"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = bottomPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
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

        if (user != null) {
            item {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    elevated = true,
                    cornerRadius = 24.dp,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp),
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
                        if (user.isDemoMode && isDemoSession) {
                            DemoBadge()
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = stringResource(R.string.profile_children_section),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() },
            )
        }

        items(children, key = { it.child.id }) { summary ->
            val schoolName = ParentDisplayFormatters.formatSchoolName(
                child = summary.child,
                isHindi = isHindi,
                emptyFallback = stringResource(R.string.school_fallback_name),
            )
            val classRoll = ParentDisplayFormatters.formatClassAndRoll(
                className = summary.child.className,
                section = summary.child.section,
                rollNumber = summary.child.rollNumber,
                isHindi = isHindi,
            )
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ChildAvatarImage(
                        photoUrl = summary.child.photoUrl,
                        contentDescription = summary.child.displayName(isHindi),
                        size = 40.dp,
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 6.dp),
                    ) {
                        Text(
                            text = summary.child.displayName(isHindi),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = schoolName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (classRoll.isNotBlank()) {
                            Text(
                                text = classRoll,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        val isLeft = summary.child.status == ChildEnrollmentStatus.LEFT
                        val untilText = if (isLeft) {
                            summary.child.readOnlyUntilMs
                                ?.takeIf { it > 0L }
                                ?.let { ParentDisplayFormatters.formatDateMs(it, isHindi = isHindi) }
                                .orEmpty()
                        } else {
                            ""
                        }
                        val statusChipText = when {
                            isLeft && untilText.isNotBlank() ->
                                stringResource(R.string.child_left_view_only_until_format, untilText)
                            isLeft -> stringResource(R.string.child_status_left)
                            else -> stringResource(R.string.child_status_active)
                        }
                        StatusChip(
                            text = statusChipText,
                            tone = if (isLeft) StatusTone.DANGER else StatusTone.SUCCESS,
                            cornerRadius = 8.dp,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 3.dp),
                            textStyle = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.testTag("profile_child_status_${summary.child.id}"),
                        )
                    }
                    if (summary.child.isDemo && isDemoSession) {
                        DemoBadge()
                    }
                }
                if (isUsingFirestore &&
                    !isDemoSession &&
                    !summary.child.isDemo &&
                    summary.child.documentPath.isNotBlank() &&
                    selfUnlinkSupported
                ) {
                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(4.dp))
                    TextButton(
                        onClick = { onRemoveChildAccess(summary) },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("remove_child_access_${summary.child.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LinkOff,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.remove_child_access_button))
                    }
                }
            }
        }

        if (isUsingFirestore || isDemoSession) {
            item {
                OutlinedButton(
                    onClick = onOpenAddChildDialog,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("profile_add_child_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = stringResource(R.string.add_child_button))
                }
            }
        }

        item {
            Text(
                text = stringResource(R.string.profile_preferences_section),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() },
            )
        }

        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
            ) {
                Text(
                    text = stringResource(R.string.language_label),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = language == AppLanguage.HINDI,
                        onClick = { onLanguageChange(AppLanguage.HINDI) },
                        label = { Text(stringResource(R.string.language_hindi)) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("lang_hindi_chip"),
                    )
                    FilterChip(
                        selected = language == AppLanguage.ENGLISH,
                        onClick = { onLanguageChange(AppLanguage.ENGLISH) },
                        label = { Text(stringResource(R.string.language_english)) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("lang_english_chip"),
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = stringResource(R.string.theme_label),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = themeMode == ThemeMode.SYSTEM,
                        onClick = { onThemeChange(ThemeMode.SYSTEM) },
                        label = { Text(stringResource(R.string.theme_system)) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("theme_system_chip"),
                    )
                    FilterChip(
                        selected = themeMode == ThemeMode.LIGHT,
                        onClick = { onThemeChange(ThemeMode.LIGHT) },
                        label = { Text(stringResource(R.string.theme_light)) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("theme_light_chip"),
                    )
                    FilterChip(
                        selected = themeMode == ThemeMode.DARK,
                        onClick = { onThemeChange(ThemeMode.DARK) },
                        label = { Text(stringResource(R.string.theme_dark)) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("theme_dark_chip"),
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsNone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.notifications_label),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.notifications_coming_soon),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = false,
                        onCheckedChange = {},
                        enabled = false,
                        modifier = Modifier.testTag("notifications_disabled_switch"),
                    )
                }
            }
        }

        item {
            Text(
                text = stringResource(R.string.privacy_security_section),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .semantics { heading() }
                    .testTag("privacy_security_heading"),
            )
        }

        item {
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("privacy_security_card"),
                cornerRadius = 24.dp,
            ) {
                val appLockCd = stringResource(R.string.app_lock_switch_title)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.app_lock_switch_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.app_lock_switch_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = appLockEnabled,
                        onCheckedChange = onAppLockToggle,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .semantics { contentDescription = appLockCd }
                            .testTag("app_lock_switch"),
                    )
                }

                if (appLockEnrollmentHelpVisible) {
                    Spacer(modifier = Modifier.height(10.dp))
                    StatusMessageBox(
                        tone = StatusTone.INFO,
                        message = stringResource(R.string.app_lock_no_credential_message),
                        icon = Icons.Rounded.Info,
                        iconContentDescription = null,
                        cornerRadius = 14.dp,
                        contentPadding = PaddingValues(10.dp),
                        testTag = "app_lock_no_credential_banner",
                    )
                }

                if (appLockEnabled) {
                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.app_lock_grace_label),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = appLockGraceDelay == AppLockGraceDelay.IMMEDIATE,
                            onClick = { onAppLockGraceDelayChange(AppLockGraceDelay.IMMEDIATE) },
                            label = { Text(stringResource(R.string.app_lock_grace_immediate)) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("app_lock_grace_immediate"),
                        )
                        FilterChip(
                            selected = appLockGraceDelay == AppLockGraceDelay.SECONDS_30,
                            onClick = { onAppLockGraceDelayChange(AppLockGraceDelay.SECONDS_30) },
                            label = { Text(stringResource(R.string.app_lock_grace_30s)) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("app_lock_grace_30s"),
                        )
                        FilterChip(
                            selected = appLockGraceDelay == AppLockGraceDelay.MINUTES_2,
                            onClick = { onAppLockGraceDelayChange(AppLockGraceDelay.MINUTES_2) },
                            label = { Text(stringResource(R.string.app_lock_grace_2m)) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("app_lock_grace_2m"),
                        )
                        FilterChip(
                            selected = appLockGraceDelay == AppLockGraceDelay.MINUTES_5,
                            onClick = { onAppLockGraceDelayChange(AppLockGraceDelay.MINUTES_5) },
                            label = { Text(stringResource(R.string.app_lock_grace_5m)) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("app_lock_grace_5m"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(12.dp))

                val crashReportsCd = stringResource(R.string.crash_reports_switch_title)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PrivacyTip,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.crash_reports_switch_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.crash_reports_switch_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = crashReportsEnabled,
                        onCheckedChange = onCrashReportsToggle,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .semantics { contentDescription = crashReportsCd }
                            .testTag("crash_reports_switch"),
                    )
                }
            }
        }

        if (isDebugBuild) {
            item {
                Text(
                    text = stringResource(R.string.developer_section_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.semantics { heading() },
                )
            }

            item {
                LiquidGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dev_mode_section"),
                    cornerRadius = 24.dp,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BugReport,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                        )
                        Text(
                            text = stringResource(R.string.developer_data_state_label),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = demoDataMode == DemoDataMode.NORMAL,
                            onClick = { onDemoDataModeChange(DemoDataMode.NORMAL) },
                            label = { Text(stringResource(R.string.dev_mode_normal)) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("dev_mode_normal_chip"),
                        )
                        FilterChip(
                            selected = demoDataMode == DemoDataMode.LOADING,
                            onClick = { onDemoDataModeChange(DemoDataMode.LOADING) },
                            label = { Text(stringResource(R.string.dev_mode_loading)) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("dev_mode_loading_chip"),
                        )
                        FilterChip(
                            selected = demoDataMode == DemoDataMode.EMPTY,
                            onClick = { onDemoDataModeChange(DemoDataMode.EMPTY) },
                            label = { Text(stringResource(R.string.dev_mode_empty)) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("dev_mode_empty_chip"),
                        )
                        FilterChip(
                            selected = demoDataMode == DemoDataMode.ERROR,
                            onClick = { onDemoDataModeChange(DemoDataMode.ERROR) },
                            label = { Text(stringResource(R.string.dev_mode_error)) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("dev_mode_error_chip"),
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.dev_data_source_label),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = debugDataSourceOverride == DebugDataSourceOverride.AUTO,
                            onClick = { onDebugDataSourceOverrideChange(DebugDataSourceOverride.AUTO) },
                            label = { Text(stringResource(R.string.dev_data_source_auto)) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("dev_source_auto_chip"),
                        )
                        FilterChip(
                            selected = debugDataSourceOverride == DebugDataSourceOverride.FAKE,
                            onClick = { onDebugDataSourceOverrideChange(DebugDataSourceOverride.FAKE) },
                            label = { Text(stringResource(R.string.dev_data_source_demo)) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("dev_source_demo_chip"),
                        )
                        FilterChip(
                            selected = debugDataSourceOverride == DebugDataSourceOverride.FIRESTORE,
                            onClick = { onDebugDataSourceOverrideChange(DebugDataSourceOverride.FIRESTORE) },
                            label = { Text(stringResource(R.string.dev_data_source_firestore)) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("dev_source_firestore_chip"),
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.dev_consent_geography_label),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = debugConsentGeography == DebugConsentGeography.DISABLED,
                            onClick = { onDebugConsentGeographyChange(DebugConsentGeography.DISABLED) },
                            label = { Text(stringResource(R.string.dev_consent_geo_system)) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("dev_consent_system_chip"),
                        )
                        FilterChip(
                            selected = debugConsentGeography == DebugConsentGeography.EEA,
                            onClick = { onDebugConsentGeographyChange(DebugConsentGeography.EEA) },
                            label = { Text(stringResource(R.string.dev_consent_geo_eea)) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("dev_consent_eea_chip"),
                        )
                        FilterChip(
                            selected = debugConsentGeography == DebugConsentGeography.NOT_EEA,
                            onClick = { onDebugConsentGeographyChange(DebugConsentGeography.NOT_EEA) },
                            label = { Text(stringResource(R.string.dev_consent_geo_not_eea)) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("dev_consent_non_eea_chip"),
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = { showDebugCrashConfirm = true },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("debug_test_crash_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = stringResource(R.string.dev_test_crash_button))
                    }
                }
            }
        }

        item {
            Text(
                text = stringResource(R.string.profile_help_section),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .semantics { heading() }
                    .testTag("profile_help_heading"),
            )
        }

        item {
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_help_card"),
                cornerRadius = 24.dp,
            ) {
                TextButton(
                    onClick = onOpenLinkCheck,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("profile_link_check_button"),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.FactCheck,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.profile_link_check_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.profile_link_check_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.add_child_faq_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.add_child_faq_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("profile_add_child_faq_body"),
                )
            }
        }

        item {
            Text(
                text = stringResource(R.string.about_section_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() },
            )
        }

        item {
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("about_app_card"),
                cornerRadius = 24.dp,
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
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

        item {
            Text(
                text = stringResource(R.string.legal_section_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() },
            )
        }

        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
            ) {
                TextButton(
                    onClick = onOpenPrivacyPolicy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("privacy_link_button"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Policy,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.privacy_policy_link),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
                HorizontalDivider()
                TextButton(
                    onClick = onOpenTerms,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("terms_link_button"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Description,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.terms_link),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
                HorizontalDivider()
                SupportContactRow(
                    supportEmail = legalSupportConfig.supportEmail,
                    onLaunchFailed = onShowExternalLinkError,
                )
                HorizontalDivider()
                OpenSourceLicensesRow(onClick = onOpenLicenses)
                if (isPrivacyOptionsRequired) {
                    HorizontalDivider()
                    TextButton(
                        onClick = onOpenAdPrivacyOptions,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("ad_privacy_options_button"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PrivacyTip,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.ad_privacy_options_button),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                    }
                }
                HorizontalDivider()
                TextButton(
                    onClick = onOpenDeleteRequest,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("delete_account_button"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.delete_account_button),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onSignOut,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sign_out_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.sign_out_button),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }

    if (showDebugCrashConfirm && isDebugBuild) {
        AlertDialog(
            onDismissRequest = { showDebugCrashConfirm = false },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = {
                Text(
                    text = stringResource(R.string.dev_test_crash_confirm_title),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.dev_test_crash_confirm_message),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDebugCrashConfirm = false
                        onDebugTestCrash()
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("debug_test_crash_confirm_button"),
                ) {
                    Text(stringResource(R.string.dev_test_crash_confirm_cta))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDebugCrashConfirm = false },
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Text(
                        text = stringResource(R.string.cancel_label),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            },
        )
    }
}
