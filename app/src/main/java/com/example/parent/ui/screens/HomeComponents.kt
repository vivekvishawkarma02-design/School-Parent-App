package com.example.parent.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.parent.R
import com.example.parent.bus.BusBoardingStatus
import com.example.parent.bus.BusTrackingEngine
import com.example.parent.data.ParentSuiteLocalPrefs
import com.example.parent.model.ChildSummary
import com.example.parent.model.ParentInstitutionMode
import com.example.parent.model.TransportInfo
import com.example.parent.ui.design.AppAvatar
import com.example.parent.ui.design.DesignStatusChip
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.InfoCard
import com.example.parent.ui.design.SectionHeader
import com.example.parent.ui.design.StatCard
import com.example.parent.ui.state.HomeBusRowState
import com.example.parent.ui.theme.DemoBadge
import com.example.parent.ui.theme.ParentDisplayFormatters
import com.example.parent.ui.theme.StatusMessageBox
import com.example.parent.ui.theme.StatusTone
import com.example.parent.ui.theme.rememberStatusToneColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HomeSelectedChildCard(
    summary: ChildSummary,
    isSingleChild: Boolean,
    isHindi: Boolean,
    isDemoSession: Boolean,
    onOpenSwitcher: (() -> Unit)?,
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
    val showIdCardSheetState = androidx.compose.runtime.remember(summary.child.id) {
        androidx.compose.runtime.mutableStateOf(false)
    }

    InfoCard(
        elevated = true,
        contentPadding = PaddingValues(
            horizontal = DesignTokens.Spacing.md,
            vertical = DesignTokens.Spacing.sm,
        ),
        onClick = onOpenSwitcher,
        testTag = if (isSingleChild) "single_child_card" else "selected_child_card",
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                AppAvatar(
                    name = childName,
                    photoUrl = summary.child.photoUrl,
                    contentDescription = stringResource(R.string.single_child_label),
                    size = 42.dp,
                )
                androidx.compose.material3.FilledTonalIconButton(
                    onClick = { showIdCardSheetState.value = true },
                    modifier = Modifier
                        .size(DesignTokens.Touch.minTarget)
                        .testTag("home_digital_id_card_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = stringResource(R.string.home_digital_id_card_button),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = childName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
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
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val admText = summary.child.admissionNo.trim()
                    .takeIf { it.isNotEmpty() }
                    ?.let { stringResource(R.string.child_admission_format, it) }
                val sessionText = summary.child.session.trim().takeIf { it.isNotEmpty() }
                val admSessionLine = listOfNotNull(admText, sessionText).joinToString(" · ")
                if (admSessionLine.isNotBlank()) {
                    Text(
                        text = admSessionLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("selected_child_adm_session"),
                    )
                }
            }
            if (isDemoSession && summary.child.isDemo) {
                DemoBadge()
            }
            if (onOpenSwitcher != null) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.home_switch_child_hint),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
        val context = androidx.compose.ui.platform.LocalContext.current
        val instMode = ParentSuiteLocalPrefs.getInstitutionModeOverride(context)
            ?: ParentInstitutionMode.SCHOOL
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
        ) {
            DesignStatusChip(
                text = if (isHindi) instMode.labelHi else instMode.labelEn,
                tone = StatusTone.INFO,
            )
            DesignStatusChip(
                text = if (isHindi) {
                    "उपस्थिति: ${summary.attendanceSummary.percentage}%"
                } else {
                    "Attendance: ${summary.attendanceSummary.percentage}%"
                },
                tone = if (summary.attendanceSummary.percentage >= 75) StatusTone.SUCCESS else StatusTone.WARNING,
            )
            DesignStatusChip(
                text = if (isHindi) {
                    "परीक्षाएँ: ${summary.results.size} · डायरी: ${summary.diaryEntries.size}"
                } else {
                    "Exams: ${summary.results.size} · Diary: ${summary.diaryEntries.size}"
                },
                tone = StatusTone.NEUTRAL,
            )
        }
        if (showIdCardSheetState.value) {
            ChildDigitalIdCardSheet(
                summary = summary,
                isHindi = isHindi,
                isDemoSession = isDemoSession,
                onDismiss = { showIdCardSheetState.value = false },
            )
        }
    }
}

@Composable
internal fun HomeChildChipRow(
    children: List<ChildSummary>,
    selectedChildIndex: Int,
    isHindi: Boolean,
    onSelectChild: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)) {
        Text(
            text = stringResource(R.string.select_child_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { heading() },
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)) {
            itemsIndexed(children, key = { _, item -> item.child.id }) { index, summary ->
                val selected = index == selectedChildIndex
                val chipClassLabel = listOf(
                    summary.child.className.trim(),
                    summary.child.section.trim(),
                ).filter { it.isNotEmpty() }.joinToString("-")
                val chipLabel = if (chipClassLabel.isNotEmpty()) {
                    "${summary.child.displayName(isHindi)} • $chipClassLabel"
                } else {
                    summary.child.displayName(isHindi)
                }
                val allowTwoLines = LocalDensity.current.fontScale >= 1.5f
                FilterChip(
                    selected = selected,
                    onClick = { onSelectChild(index) },
                    label = {
                        Text(
                            text = chipLabel,
                            maxLines = if (allowTwoLines) 2 else 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    shape = RoundedCornerShape(DesignTokens.Radius.card),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier
                        .widthIn(max = 280.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("child_chip_${summary.child.id}"),
                )
            }
        }
    }
}

@Composable
internal fun HomeTodayStatsGrid(
    attendanceText: String,
    attendanceTone: StatusTone,
    homeworkDueToday: Int,
    feeDueText: String,
    hasDueFees: Boolean,
    unreadNoticesCount: Int,
    onOpenAttendance: () -> Unit,
    onOpenDiary: () -> Unit,
    onOpenFees: () -> Unit,
    onOpenNotices: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_today_glance_card"),
        verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
    ) {
        SectionHeader(title = stringResource(R.string.home_today_section))
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            // Keep 2x2 grid on 320dp phones (288dp inner width -> ~140dp/card) so cards stay above fold at 2.0x font scale; collapse only for split-screen (<292dp).
            val useSingleColumn = maxWidth < 260.dp
            if (useSingleColumn) {
                Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)) {
                    StatCard(
                        label = stringResource(R.string.home_stat_attendance),
                        value = attendanceText,
                        icon = Icons.Rounded.CheckCircle,
                        tone = attendanceTone,
                        onClick = onOpenAttendance,
                        testTag = "home_stat_attendance",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    StatCard(
                        label = stringResource(R.string.home_stat_homework),
                        value = homeworkDueToday.toString(),
                        icon = Icons.AutoMirrored.Rounded.MenuBook,
                        tone = if (homeworkDueToday > 0) StatusTone.WARNING else StatusTone.INFO,
                        onClick = onOpenDiary,
                        testTag = "home_stat_homework",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    StatCard(
                        label = stringResource(R.string.home_stat_fees),
                        value = feeDueText,
                        icon = Icons.Rounded.AccountBalanceWallet,
                        tone = if (hasDueFees) StatusTone.WARNING else StatusTone.SUCCESS,
                        onClick = onOpenFees,
                        testTag = "home_stat_fees",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    StatCard(
                        label = stringResource(R.string.home_stat_notices),
                        value = unreadNoticesCount.toString(),
                        icon = Icons.Rounded.Campaign,
                        tone = if (unreadNoticesCount > 0) StatusTone.INFO else StatusTone.NEUTRAL,
                        onClick = onOpenNotices,
                        testTag = "home_stat_notices",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                    ) {
                        StatCard(
                            label = stringResource(R.string.home_stat_attendance),
                            value = attendanceText,
                            icon = Icons.Rounded.CheckCircle,
                            tone = attendanceTone,
                            onClick = onOpenAttendance,
                            testTag = "home_stat_attendance",
                            modifier = Modifier.weight(1f),
                        )
                        StatCard(
                            label = stringResource(R.string.home_stat_homework),
                            value = homeworkDueToday.toString(),
                            icon = Icons.AutoMirrored.Rounded.MenuBook,
                            tone = if (homeworkDueToday > 0) StatusTone.WARNING else StatusTone.INFO,
                            onClick = onOpenDiary,
                            testTag = "home_stat_homework",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                    ) {
                        StatCard(
                            label = stringResource(R.string.home_stat_fees),
                            value = feeDueText,
                            icon = Icons.Rounded.AccountBalanceWallet,
                            tone = if (hasDueFees) StatusTone.WARNING else StatusTone.SUCCESS,
                            onClick = onOpenFees,
                            testTag = "home_stat_fees",
                            modifier = Modifier.weight(1f),
                        )
                        StatCard(
                            label = stringResource(R.string.home_stat_notices),
                            value = unreadNoticesCount.toString(),
                            icon = Icons.Rounded.Campaign,
                            tone = if (unreadNoticesCount > 0) StatusTone.INFO else StatusTone.NEUTRAL,
                            onClick = onOpenNotices,
                            testTag = "home_stat_notices",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun HomeFeeDueBanner(
    amountText: String,
    dueDateText: String,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(DesignTokens.Radius.card)
    val subtitle = if (dueDateText.isNotBlank() && dueDateText != "—") {
        stringResource(R.string.due_by_format, dueDateText)
    } else {
        stringResource(R.string.tap_to_view)
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = DesignTokens.Touch.minTarget)
            .minimumInteractiveComponentSize()
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("home_fee_due_banner"),
    ) {
        StatusMessageBox(
            tone = StatusTone.WARNING,
            title = stringResource(R.string.home_fee_due_banner, amountText),
            message = subtitle,
            icon = Icons.Rounded.AccountBalanceWallet,
            cornerRadius = DesignTokens.Radius.card,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HomeTransportSummaryCard(
    transport: TransportInfo,
    busRowUiState: HomeBusRowState? = null,
    isHindi: Boolean = true,
    onOpenBusTracking: () -> Unit = {},
) {
    InfoCard(
        elevated = false,
        testTag = "home_transport_card",
    ) {
        Text(
            text = stringResource(R.string.home_transport_title),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xxs))
        if (transport.busName.isNotBlank()) {
            Text(
                text = stringResource(R.string.transport_bus_format, transport.busName),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        if (transport.busNumber.isNotBlank()) {
            Text(
                text = stringResource(R.string.transport_bus_number_format, transport.busNumber),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (transport.stopName.isNotBlank()) {
            Text(
                text = stringResource(R.string.transport_stop_format, transport.stopName),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (transport.pickupTime.isNotBlank()) {
            Text(
                text = stringResource(R.string.transport_pickup_time_format, transport.pickupTime),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (busRowUiState != null && busRowUiState.visible) {
            Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_bus_row"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs)) {
                    Text(
                        text = stringResource(R.string.bus_row_label),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    val boarding = busRowUiState.boardingStatus
                    val boardingLabel = if (boarding != null) {
                        BusTrackingEngine.formatBoardingSummary(boarding, isHindi)
                    } else {
                        stringResource(R.string.bus_boarding_waiting)
                    }
                    val boardingTone = when (boarding?.status) {
                        BusBoardingStatus.BOARDED -> StatusTone.INFO
                        BusBoardingStatus.DROPPED -> StatusTone.SUCCESS
                        BusBoardingStatus.ABSENT -> StatusTone.WARNING
                        else -> StatusTone.NEUTRAL
                    }
                    DesignStatusChip(
                        text = boardingLabel,
                        tone = boardingTone,
                        testTag = "home_bus_boarding_chip",
                    )
                }

                FilledTonalButton(
                    onClick = onOpenBusTracking,
                    shape = RoundedCornerShape(DesignTokens.Radius.button),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = DesignTokens.Touch.minTarget)
                        .minimumInteractiveComponentSize()
                        .testTag("home_track_bus_button"),
                ) {
                    val eta = busRowUiState.liveEta
                    val etaSuffix = when {
                        eta?.arrivingNow == true -> " • ${BusTrackingEngine.formatEtaLabel(eta, isHindi)}"
                        eta?.minutes != null -> " • ${stringResource(R.string.bus_eta_short_format, eta.minutes)}"
                        else -> ""
                    }
                    Text(
                        text = "${stringResource(R.string.track_bus_button)}$etaSuffix",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
internal fun HomeChildLeftStatusBanner(
    readOnlyUntilMs: Long?,
    leftDateLabel: String,
    isHindi: Boolean,
) {
    val untilLabel = readOnlyUntilMs
        ?.takeIf { it > 0L }
        ?.let { ParentDisplayFormatters.formatDateMs(it, isHindi = isHindi) }
        .orEmpty()
    val bannerTitle = if (untilLabel.isNotBlank()) {
        stringResource(R.string.child_left_view_only_until_format, untilLabel)
    } else {
        stringResource(R.string.child_left_banner_title)
    }
    val bannerSubtitle = if (untilLabel.isBlank() && leftDateLabel.isNotBlank()) {
        stringResource(R.string.child_left_date_format, leftDateLabel)
    } else {
        ""
    }
    StatusMessageBox(
        tone = StatusTone.DANGER,
        title = bannerTitle,
        message = bannerSubtitle,
        icon = Icons.Rounded.WarningAmber,
        cornerRadius = DesignTokens.Radius.card,
        testTag = "child_left_banner",
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HomeSummaryCard(
    title: String,
    headline: String,
    subtitle: String,
    icon: ImageVector,
    iconTone: StatusTone,
    showDemoBadge: Boolean,
    testTag: String,
    onClick: () -> Unit,
    badgeText: String? = null,
    badgeTestTag: String? = null,
) {
    val toneColors = rememberStatusToneColors(iconTone)
    InfoCard(
        elevated = false,
        onClick = onClick,
        testTag = testTag,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm),
        ) {
            Surface(
                shape = RoundedCornerShape(DesignTokens.Radius.button),
                color = toneColors.containerColor,
                border = BorderStroke(1.dp, toneColors.borderColor),
                modifier = Modifier.size(46.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = toneColors.onContainerColor,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = DesignTokens.Spacing.xs),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
                    ) {
                        if (!badgeText.isNullOrBlank()) {
                            DesignStatusChip(
                                text = badgeText,
                                tone = StatusTone.INFO,
                                testTag = badgeTestTag,
                            )
                        }
                        if (showDemoBadge) {
                            DemoBadge()
                        }
                    }
                }
                Text(
                    text = headline,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
