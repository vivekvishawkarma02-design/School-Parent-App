package com.example.parent.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.parent.R
import com.example.parent.ads.DebugConsentGeography
import com.example.parent.model.AppLockGraceDelay
import com.example.parent.model.ChildEnrollmentStatus
import com.example.parent.model.ChildSummary
import com.example.parent.model.DebugDataSourceOverride
import com.example.parent.model.DemoDataMode
import com.example.parent.ui.design.AppAvatar
import com.example.parent.ui.design.DesignStatusChip
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.DestructiveButton
import com.example.parent.ui.design.InfoCard
import com.example.parent.ui.design.ListItemRow
import com.example.parent.ui.theme.DemoBadge
import com.example.parent.ui.theme.ParentDisplayFormatters
import com.example.parent.ui.theme.StatusMessageBox
import com.example.parent.ui.theme.StatusTone

@Composable
internal fun ProfileChildRowItem(
    summary: ChildSummary,
    isSelected: Boolean,
    isHindi: Boolean,
    isDemoSession: Boolean,
    isUsingFirestore: Boolean,
    selfUnlinkSupported: Boolean,
    onSelect: (() -> Unit)?,
    onRemoveChildAccess: (ChildSummary) -> Unit,
) {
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
    val childName = summary.child.displayName(isHindi)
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
        isLeft && untilText.isNotBlank() -> stringResource(R.string.child_left_view_only_until_format, untilText)
        isLeft -> stringResource(R.string.child_status_left)
        else -> stringResource(R.string.child_status_active)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        ListItemRow(
            title = childName,
            subtitle = listOf(schoolName, classRoll).filter { it.isNotBlank() }.joinToString(" • "),
            leading = {
                AppAvatar(
                    name = childName,
                    photoUrl = summary.child.photoUrl,
                    contentDescription = childName,
                    size = 40.dp,
                )
            },
            trailing = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                ) {
                    if (summary.child.isDemo && isDemoSession) {
                        DemoBadge()
                    }
                    if (isSelected && onSelect != null) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = stringResource(R.string.ui_selected_label),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            },
            onClick = onSelect,
            testTag = "profile_child_row_${summary.child.id}",
        )
        val compactPaddingStart = if (LocalDensity.current.fontScale >= 1.5f) 0.dp else 52.dp
        DesignStatusChip(
            text = statusChipText,
            tone = if (isLeft) StatusTone.DANGER else StatusTone.SUCCESS,
            testTag = "profile_child_status_${summary.child.id}",
            modifier = Modifier.padding(start = compactPaddingStart, bottom = DesignTokens.Spacing.xs),
        )
        if (isUsingFirestore &&
            !isDemoSession &&
            !summary.child.isDemo &&
            summary.child.documentPath.isNotBlank() &&
            selfUnlinkSupported
        ) {
            TextButton(
                onClick = { onRemoveChildAccess(summary) },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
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
                Text(
                    text = stringResource(R.string.remove_child_access_button),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ProfileSecurityCard(
    appLockEnabled: Boolean,
    appLockGraceDelay: AppLockGraceDelay,
    appLockEnrollmentHelpVisible: Boolean,
    onAppLockToggle: (Boolean) -> Unit,
    onAppLockGraceDelayChange: (AppLockGraceDelay) -> Unit,
    crashReportsEnabled: Boolean,
    onCrashReportsToggle: (Boolean) -> Unit,
) {
    InfoCard(testTag = "privacy_security_card") {
        val appLockCd = stringResource(R.string.app_lock_switch_title)
        ListItemRow(
            title = stringResource(R.string.app_lock_switch_title),
            subtitle = stringResource(R.string.app_lock_switch_subtitle),
            leadingIcon = Icons.Rounded.Lock,
            trailing = {
                Switch(
                    checked = appLockEnabled,
                    onCheckedChange = onAppLockToggle,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .semantics { contentDescription = appLockCd }
                        .testTag("app_lock_switch"),
                )
            },
        )

        if (appLockEnrollmentHelpVisible) {
            Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
            StatusMessageBox(
                tone = StatusTone.INFO,
                message = stringResource(R.string.app_lock_no_credential_message),
                icon = Icons.Rounded.Info,
                iconContentDescription = null,
                cornerRadius = DesignTokens.Radius.button,
                contentPadding = PaddingValues(10.dp),
                testTag = "app_lock_no_credential_banner",
            )
        }

        if (appLockEnabled) {
            Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))
            Text(
                text = stringResource(R.string.app_lock_grace_label),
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
                    selected = appLockGraceDelay == AppLockGraceDelay.IMMEDIATE,
                    onClick = { onAppLockGraceDelayChange(AppLockGraceDelay.IMMEDIATE) },
                    label = { Text(stringResource(R.string.app_lock_grace_immediate), maxLines = 2, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("app_lock_grace_immediate"),
                )
                FilterChip(
                    selected = appLockGraceDelay == AppLockGraceDelay.SECONDS_30,
                    onClick = { onAppLockGraceDelayChange(AppLockGraceDelay.SECONDS_30) },
                    label = { Text(stringResource(R.string.app_lock_grace_30s), maxLines = 2, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("app_lock_grace_30s"),
                )
                FilterChip(
                    selected = appLockGraceDelay == AppLockGraceDelay.MINUTES_2,
                    onClick = { onAppLockGraceDelayChange(AppLockGraceDelay.MINUTES_2) },
                    label = { Text(stringResource(R.string.app_lock_grace_2m), maxLines = 2, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("app_lock_grace_2m"),
                )
                FilterChip(
                    selected = appLockGraceDelay == AppLockGraceDelay.MINUTES_5,
                    onClick = { onAppLockGraceDelayChange(AppLockGraceDelay.MINUTES_5) },
                    label = { Text(stringResource(R.string.app_lock_grace_5m), maxLines = 2, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("app_lock_grace_5m"),
                )
            }
        }

        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
        HorizontalDivider()
        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))

        val crashReportsCd = stringResource(R.string.crash_reports_switch_title)
        ListItemRow(
            title = stringResource(R.string.crash_reports_switch_title),
            subtitle = stringResource(R.string.crash_reports_switch_subtitle),
            leadingIcon = Icons.Rounded.PrivacyTip,
            trailing = {
                Switch(
                    checked = crashReportsEnabled,
                    onCheckedChange = onCrashReportsToggle,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .semantics { contentDescription = crashReportsCd }
                        .testTag("crash_reports_switch"),
                )
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ProfileDeveloperCard(
    demoDataMode: DemoDataMode,
    onDemoDataModeChange: (DemoDataMode) -> Unit,
    debugDataSourceOverride: DebugDataSourceOverride,
    onDebugDataSourceOverrideChange: (DebugDataSourceOverride) -> Unit,
    debugConsentGeography: DebugConsentGeography,
    onDebugConsentGeographyChange: (DebugConsentGeography) -> Unit,
    onRequestTestCrash: () -> Unit,
) {
    InfoCard(testTag = "dev_mode_section") {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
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
        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
        ) {
            FilterChip(
                selected = demoDataMode == DemoDataMode.NORMAL,
                onClick = { onDemoDataModeChange(DemoDataMode.NORMAL) },
                label = { Text(stringResource(R.string.dev_mode_normal), maxLines = 2, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("dev_mode_normal_chip"),
            )
            FilterChip(
                selected = demoDataMode == DemoDataMode.LOADING,
                onClick = { onDemoDataModeChange(DemoDataMode.LOADING) },
                label = { Text(stringResource(R.string.dev_mode_loading), maxLines = 2, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("dev_mode_loading_chip"),
            )
            FilterChip(
                selected = demoDataMode == DemoDataMode.EMPTY,
                onClick = { onDemoDataModeChange(DemoDataMode.EMPTY) },
                label = { Text(stringResource(R.string.dev_mode_empty), maxLines = 2, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("dev_mode_empty_chip"),
            )
            FilterChip(
                selected = demoDataMode == DemoDataMode.ERROR,
                onClick = { onDemoDataModeChange(DemoDataMode.ERROR) },
                label = { Text(stringResource(R.string.dev_mode_error), maxLines = 2, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("dev_mode_error_chip"),
            )
        }

        Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))
        HorizontalDivider()
        Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))

        Text(
            text = stringResource(R.string.dev_data_source_label),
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
                selected = debugDataSourceOverride == DebugDataSourceOverride.AUTO,
                onClick = { onDebugDataSourceOverrideChange(DebugDataSourceOverride.AUTO) },
                label = { Text(stringResource(R.string.dev_data_source_auto), maxLines = 2, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("dev_source_auto_chip"),
            )
            FilterChip(
                selected = debugDataSourceOverride == DebugDataSourceOverride.FAKE,
                onClick = { onDebugDataSourceOverrideChange(DebugDataSourceOverride.FAKE) },
                label = { Text(stringResource(R.string.dev_data_source_demo), maxLines = 2, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("dev_source_demo_chip"),
            )
            FilterChip(
                selected = debugDataSourceOverride == DebugDataSourceOverride.FIRESTORE,
                onClick = { onDebugDataSourceOverrideChange(DebugDataSourceOverride.FIRESTORE) },
                label = { Text(stringResource(R.string.dev_data_source_firestore), maxLines = 2, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("dev_source_firestore_chip"),
            )
        }

        Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))
        HorizontalDivider()
        Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))

        Text(
            text = stringResource(R.string.dev_consent_geography_label),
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
                selected = debugConsentGeography == DebugConsentGeography.DISABLED,
                onClick = { onDebugConsentGeographyChange(DebugConsentGeography.DISABLED) },
                label = { Text(stringResource(R.string.dev_consent_geo_system), maxLines = 2, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("dev_consent_system_chip"),
            )
            FilterChip(
                selected = debugConsentGeography == DebugConsentGeography.EEA,
                onClick = { onDebugConsentGeographyChange(DebugConsentGeography.EEA) },
                label = { Text(stringResource(R.string.dev_consent_geo_eea), maxLines = 2, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("dev_consent_eea_chip"),
            )
            FilterChip(
                selected = debugConsentGeography == DebugConsentGeography.NOT_EEA,
                onClick = { onDebugConsentGeographyChange(DebugConsentGeography.NOT_EEA) },
                label = { Text(stringResource(R.string.dev_consent_geo_not_eea), maxLines = 2, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("dev_consent_non_eea_chip"),
            )
        }

        Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))
        HorizontalDivider()
        Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))

        DestructiveButton(
            text = stringResource(R.string.dev_test_crash_button),
            icon = Icons.Rounded.WarningAmber,
            filled = false,
            onClick = onRequestTestCrash,
            modifier = Modifier.fillMaxWidth(),
            testTag = "debug_test_crash_button",
        )
    }
}
