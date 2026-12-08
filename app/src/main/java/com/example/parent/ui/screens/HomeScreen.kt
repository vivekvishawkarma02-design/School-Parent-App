package com.example.parent.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.parent.R
import com.example.parent.data.DataErrorKind
import com.example.parent.model.AttendanceStatus
import com.example.parent.model.ChildEnrollmentStatus
import com.example.parent.model.ChildSummary
import com.example.parent.ui.navigation.LocalFloatingBottomBarClearance
import com.example.parent.ui.state.ScreenDataState
import com.example.parent.ui.theme.AppTopHeader
import com.example.parent.ui.theme.DemoBadge
import com.example.parent.ui.theme.GlassAppUpdateRequiredCard
import com.example.parent.ui.theme.GlassEmptyStateCard
import com.example.parent.ui.theme.GlassErrorStateCard
import com.example.parent.ui.theme.GlassLoadingStateList
import com.example.parent.ui.theme.LiquidGlassCard
import com.example.parent.ui.theme.LocalReduceMotion
import com.example.parent.ui.theme.LocalSemanticColors
import com.example.parent.ui.theme.ParentDisplayFormatters
import com.example.parent.ui.theme.StaggeredGlassEntrance
import com.example.parent.ui.theme.systemBottomInsetPaddingIfNotConsumed
import com.example.parent.ui.theme.systemHorizontalCutoutPaddingIfNotConsumed

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    children: List<ChildSummary>,
    selectedChildIndex: Int,
    isHindi: Boolean,
    onSelectChild: (Int) -> Unit,
    onOpenAttendance: () -> Unit,
    onOpenFees: () -> Unit,
    onOpenNotices: () -> Unit,
    onOpenResults: () -> Unit,
    modifier: Modifier = Modifier,
    childrenState: ScreenDataState<List<ChildSummary>> =
        if (children.isEmpty()) ScreenDataState.Empty else ScreenDataState.Content(children),
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onRetry: () -> Unit = {},
    isDemoSession: Boolean = true,
    isUsingFirestore: Boolean = false,
    requiresAppUpdate: Boolean = false,
    dataErrorKind: DataErrorKind = DataErrorKind.GENERIC,
    isOnline: Boolean = true,
    linkCodeInput: String? = null,
    onLinkCodeInputChange: ((String) -> Unit)? = null,
    onSubmitLinkCode: () -> Unit = {},
    isLinkingChild: Boolean = false,
    linkCodeError: String? = null,
    linkCooldownRemainingMinutes: Int = 0,
) {
    val reduceMotion = LocalReduceMotion.current
    val semantics = LocalSemanticColors.current
    val bottomClearance = LocalFloatingBottomBarClearance.current
    var fallbackCodeInput by rememberSaveable { mutableStateOf("") }
    val resolvedCodeInput = linkCodeInput ?: fallbackCodeInput
    val resolvedCodeChange: (String) -> Unit = onLinkCodeInputChange ?: { fallbackCodeInput = it }
    val activeHeaderChild = (childrenState as? ScreenDataState.Content)?.data?.getOrNull(
        selectedChildIndex.coerceIn(0, (children.size - 1).coerceAtLeast(0)),
    ) ?: children.getOrNull(selectedChildIndex)

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier
            .fillMaxSize()
            .systemHorizontalCutoutPaddingIfNotConsumed()
            .systemBottomInsetPaddingIfNotConsumed()
            .testTag("home_pull_refresh"),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("home_list"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 24.dp + bottomClearance,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                val childClassText = activeHeaderChild?.let { summary ->
                    val cls = summary.child.className.trim()
                    val sec = summary.child.section.trim()
                    val classLabel = listOf(cls, sec).filter { it.isNotEmpty() }.joinToString("-")
                    if (classLabel.isNotEmpty()) {
                        stringResource(
                            R.string.home_child_class_format,
                            summary.child.displayName(isHindi),
                            classLabel,
                        )
                    } else {
                        summary.child.displayName(isHindi).takeIf { it.isNotBlank() }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppTopHeader(
                        title = stringResource(R.string.home_greeting),
                        subtitle = childClassText,
                        titleStyle = MaterialTheme.typography.headlineSmall,
                        subtitleTestTag = "home_header_child_class",
                        showDemoBadge = isDemoSession,
                        applySystemTopInsets = true,
                        headerTestTag = "home_section_header",
                        horizontalPadding = 0.dp,
                        topSpacingAfterInset = 0.dp,
                        bottomSpacing = 0.dp,
                    )
                    if (isDemoSession) {
                        Text(
                            text = stringResource(R.string.demo_mode_banner),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (!isOnline && children.isNotEmpty()) {
                        OfflineCachedDataBanner()
                    }
                }
            }

            item {
                if (requiresAppUpdate) {
                    GlassAppUpdateRequiredCard()
                    return@item
                }

                AnimatedContent(
                    targetState = childrenState,
                    transitionSpec = {
                        if (reduceMotion) {
                            fadeIn(snap()) togetherWith fadeOut(snap())
                        } else {
                            fadeIn() togetherWith fadeOut()
                        }
                    },
                    label = "home_state_transition",
                ) { state ->
                    when (state) {
                        ScreenDataState.Loading -> GlassLoadingStateList(
                            testTag = "home_loading_skeleton",
                            cardCount = 4,
                        )

                        ScreenDataState.Empty -> {
                            if (isUsingFirestore && !isDemoSession) {
                                LinkChildFormCard(
                                    codeInput = resolvedCodeInput,
                                    onCodeInputChange = resolvedCodeChange,
                                    onSubmitCode = onSubmitLinkCode,
                                    isSubmitting = isLinkingChild,
                                    errorMessage = linkCodeError,
                                    cooldownRemainingMinutes = linkCooldownRemainingMinutes,
                                    cardTestTag = "link_child_empty_screen",
                                )
                            } else {
                                GlassEmptyStateCard(
                                    icon = Icons.Rounded.FamilyRestroom,
                                    title = stringResource(R.string.empty_children_title),
                                    subtitle = stringResource(R.string.empty_children_subtitle),
                                    testTag = "home_empty_state",
                                )
                            }
                        }

                        ScreenDataState.Error -> GlassErrorStateCard(
                            onRetry = onRetry,
                            cardTestTag = "home_error_state",
                            retryTestTag = "home_retry_button",
                            isPermissionDenied = dataErrorKind == DataErrorKind.PERMISSION_DENIED,
                        )

                        is ScreenDataState.Content -> {
                            val loadedChildren = state.data
                            val activeSummary = loadedChildren.getOrNull(
                                selectedChildIndex.coerceIn(0, (loadedChildren.size - 1).coerceAtLeast(0)),
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                if (loadedChildren.size == 1 && activeSummary != null) {
                                    SingleChildInfoCard(
                                        summary = activeSummary,
                                        isHindi = isHindi,
                                        isDemoSession = isDemoSession,
                                    )
                                } else if (loadedChildren.size > 1 && activeSummary != null) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = stringResource(R.string.select_child_label),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.semantics { heading() },
                                        )
                                        LazyRow(
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            itemsIndexed(loadedChildren) { index, summary ->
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
                                                FilterChip(
                                                    selected = selected,
                                                    onClick = { onSelectChild(index) },
                                                    label = {
                                                        Text(
                                                            text = chipLabel,
                                                            maxLines = 1,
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
                                                    shape = RoundedCornerShape(16.dp),
                                                    border = FilterChipDefaults.filterChipBorder(
                                                        enabled = true,
                                                        selected = selected,
                                                        borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.40f),
                                                    ),
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("child_chip_${summary.child.id}"),
                                                )
                                            }
                                        }
                                    }

                                    SchoolMetaBannerCard(
                                        summary = activeSummary,
                                        isHindi = isHindi,
                                        isDemoSession = isDemoSession,
                                    )
                                }

                                if (activeSummary != null) {
                                    if (activeSummary.child.status == ChildEnrollmentStatus.LEFT) {
                                        ChildLeftStatusBanner(
                                            readOnlyUntilMs = activeSummary.child.readOnlyUntilMs,
                                            leftDateLabel = ParentDisplayFormatters.formatDate(
                                                raw = activeSummary.child.leftDateLabel,
                                                isHindi = isHindi,
                                            ),
                                            isHindi = isHindi,
                                        )
                                    }

                                    StaggeredGlassEntrance(index = 0) {
                                        TodayAtAGlanceCard(
                                            summary = activeSummary,
                                            isHindi = isHindi,
                                            presentColor = semantics.present,
                                        )
                                    }

                                    val attendance = activeSummary.attendanceSummary
                                    val (todayText, attendanceAccent) = when (attendance.todayStatus) {
                                        AttendanceStatus.PRESENT ->
                                            stringResource(R.string.status_present) to semantics.present
                                        AttendanceStatus.ABSENT ->
                                            stringResource(R.string.status_absent) to semantics.absent
                                        AttendanceStatus.LEAVE ->
                                            stringResource(R.string.status_leave) to semantics.leave
                                        AttendanceStatus.HOLIDAY ->
                                            stringResource(R.string.status_holiday) to semantics.holiday
                                        AttendanceStatus.NO_DATA ->
                                            stringResource(R.string.status_no_data) to semantics.holiday
                                    }
                                    StaggeredGlassEntrance(index = 1) {
                                        SummaryGlassCard(
                                            title = stringResource(R.string.card_today_attendance),
                                            headline = todayText,
                                            subtitle = stringResource(
                                                R.string.monthly_percentage_format,
                                                attendance.percentage,
                                            ),
                                            icon = Icons.Rounded.CheckCircle,
                                            accentColor = attendanceAccent,
                                            showDemoBadge = isDemoSession && activeSummary.child.isDemo,
                                            testTag = "home_card_attendance",
                                            onClick = onOpenAttendance,
                                        )
                                    }

                                    val fees = activeSummary.feesSummary
                                    val hasDueFees = fees.effectiveDuePaise > 0L
                                    val formattedFeeDueDate = ParentDisplayFormatters.formatDate(
                                        raw = fees.dueDateLabel,
                                        isHindi = isHindi,
                                    )
                                    val feeHeadline = if (hasDueFees) {
                                        ParentDisplayFormatters.formatRupeesFromPaise(fees.effectiveDuePaise)
                                    } else {
                                        stringResource(R.string.no_pending_fees)
                                    }
                                    val feeSubtitle = if (hasDueFees && formattedFeeDueDate.isNotBlank() && formattedFeeDueDate != "—") {
                                        stringResource(R.string.due_by_format, formattedFeeDueDate)
                                    } else {
                                        stringResource(R.string.tap_to_view)
                                    }
                                    StaggeredGlassEntrance(index = 2) {
                                        SummaryGlassCard(
                                            title = stringResource(R.string.card_pending_fees),
                                            headline = feeHeadline,
                                            subtitle = feeSubtitle,
                                            icon = Icons.Rounded.AccountBalanceWallet,
                                            accentColor = if (hasDueFees) {
                                                MaterialTheme.colorScheme.tertiary
                                            } else {
                                                semantics.present
                                            },
                                            showDemoBadge = isDemoSession && activeSummary.child.isDemo,
                                            testTag = "home_card_fees",
                                            onClick = onOpenFees,
                                        )
                                    }

                                    val latestNotice = activeSummary.latestNotices.firstOrNull()
                                    val formattedNoticeDate = latestNotice?.let {
                                        ParentDisplayFormatters.formatDate(
                                            raw = it.dateLabel,
                                            isHindi = isHindi,
                                        )
                                    }?.takeIf { it.isNotBlank() && it != "—" }
                                    StaggeredGlassEntrance(index = 3) {
                                        SummaryGlassCard(
                                            title = stringResource(R.string.card_latest_notice),
                                            headline = if (latestNotice != null) {
                                                (if (isHindi) latestNotice.titleHi else latestNotice.titleEn)
                                                    .ifBlank { stringResource(R.string.card_latest_notice) }
                                            } else {
                                                stringResource(R.string.empty_notices_title)
                                            },
                                            subtitle = formattedNoticeDate ?: stringResource(R.string.tap_to_view),
                                            icon = Icons.Rounded.Campaign,
                                            accentColor = MaterialTheme.colorScheme.primary,
                                            showDemoBadge = isDemoSession && activeSummary.child.isDemo,
                                            testTag = "home_card_notice",
                                            onClick = onOpenNotices,
                                        )
                                    }

                                    val event = activeSummary.upcomingEvent
                                    if (event.titleEn.isNotBlank() || event.titleHi.isNotBlank()) {
                                        val formattedEventDate = ParentDisplayFormatters.formatDate(
                                            raw = event.dateLabel,
                                            isHindi = isHindi,
                                        )
                                        StaggeredGlassEntrance(index = 4) {
                                            SummaryGlassCard(
                                                title = stringResource(R.string.card_upcoming_event),
                                                headline = if (isHindi) event.titleHi else event.titleEn,
                                                subtitle = listOfNotNull(
                                                    formattedEventDate.takeIf { it.isNotBlank() },
                                                    (if (isHindi) event.subtitleHi else event.subtitleEn)
                                                        .takeIf { it.isNotBlank() },
                                                ).joinToString(" • ").ifBlank { stringResource(R.string.tap_to_view) },
                                                icon = Icons.Rounded.Event,
                                                accentColor = MaterialTheme.colorScheme.secondary,
                                                showDemoBadge = isDemoSession && activeSummary.child.isDemo,
                                                testTag = "home_card_event",
                                                onClick = onOpenResults,
                                            )
                                        }
                                    }

                                    val transportInfo = activeSummary.child.transport
                                    if (transportInfo != null) {
                                        StaggeredGlassEntrance(index = 5) {
                                            TransportSummaryCard(transport = transportInfo)
                                        }
                                    }

                                    if (activeSummary.child.updatedAtMs > 0L) {
                                        val formattedTimestamp = ParentDisplayFormatters.formatDateTimeMs(
                                            ms = activeSummary.child.updatedAtMs,
                                            isHindi = isHindi,
                                        )
                                        if (formattedTimestamp.isNotBlank()) {
                                            Text(
                                                text = stringResource(R.string.last_updated_format, formattedTimestamp),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier
                                                    .padding(horizontal = 4.dp)
                                                    .testTag("home_last_updated_text"),
                                            )
                                        }
                                    }
                                    if (activeSummary.child.truncated) {
                                        Text(
                                            text = stringResource(R.string.truncated_list_note),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier
                                                .padding(horizontal = 4.dp)
                                                .testTag("home_truncated_note"),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TransportSummaryCard(
    transport: com.example.parent.model.TransportInfo,
) {
    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_transport_card"),
        cornerRadius = 22.dp,
    ) {
        Text(
            text = stringResource(R.string.home_transport_title),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.height(4.dp))
        if (transport.busName.isNotBlank()) {
            Text(
                text = stringResource(R.string.transport_bus_format, transport.busName),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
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
    }
}

@Composable
private fun ChildLeftStatusBanner(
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
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("child_left_banner"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = bannerTitle,
                tint = MaterialTheme.colorScheme.onErrorContainer,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bannerTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
                if (untilLabel.isBlank() && leftDateLabel.isNotBlank()) {
                    Text(
                        text = stringResource(R.string.child_left_date_format, leftDateLabel),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
        }
    }
}

@Composable
private fun SingleChildInfoCard(
    summary: ChildSummary,
    isHindi: Boolean,
    isDemoSession: Boolean,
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

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("single_child_card"),
        elevated = true,
        cornerRadius = 24.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(46.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = stringResource(R.string.single_child_label),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = summary.child.displayName(isHindi),
                    style = MaterialTheme.typography.titleMedium,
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
            }
            if (isDemoSession && summary.child.isDemo) {
                DemoBadge()
            }
        }
    }
}

@Composable
private fun SchoolMetaBannerCard(
    summary: ChildSummary,
    isHindi: Boolean,
    isDemoSession: Boolean,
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

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.50f),
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = schoolName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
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
            }
            if (isDemoSession && summary.child.isDemo) {
                Spacer(modifier = Modifier.width(8.dp))
                DemoBadge()
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SummaryGlassCard(
    title: String,
    headline: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    showDemoBadge: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        elevated = true,
        cornerRadius = 24.dp,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = accentColor.copy(alpha = 0.14f),
                modifier = Modifier.size(48.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accentColor,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                    if (showDemoBadge) {
                        DemoBadge()
                    }
                }
                Text(
                    text = headline,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun TodayAtAGlanceCard(
    summary: ChildSummary,
    isHindi: Boolean,
    presentColor: Color,
) {
    val event = summary.upcomingEvent
    val formattedEventDate = ParentDisplayFormatters.formatDate(
        raw = event.dateLabel,
        isHindi = isHindi,
        compact = true,
    )
    val eventText = if (event.titleEn.isNotBlank() || event.titleHi.isNotBlank()) {
        formattedEventDate.ifBlank { if (isHindi) event.titleHi else event.titleEn }
    } else {
        stringResource(R.string.glance_no_event)
    }
    val duesText = ParentDisplayFormatters.formatRupeesFromPaise(summary.feesSummary.effectiveDuePaise)

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_today_glance_card"),
        elevated = true,
        cornerRadius = 24.dp,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(R.string.home_today_glance_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GlanceMetricTile(
                label = stringResource(R.string.glance_attendance_label),
                value = "${summary.attendanceSummary.percentage}%",
                valueColor = presentColor,
                modifier = Modifier.weight(1f),
            )
            GlanceMetricTile(
                label = stringResource(R.string.glance_dues_label),
                value = duesText,
                valueColor = if (summary.feesSummary.effectiveDuePaise > 0L) {
                    MaterialTheme.colorScheme.tertiary
                } else {
                    presentColor
                },
                modifier = Modifier.weight(1f),
            )
            GlanceMetricTile(
                label = stringResource(R.string.glance_next_event_label),
                value = eventText,
                valueColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun GlanceMetricTile(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}
