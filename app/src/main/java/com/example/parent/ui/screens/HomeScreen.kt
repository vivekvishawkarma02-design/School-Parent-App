package com.example.parent.ui.screens

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.parent.R
import com.example.parent.model.AttendanceStatus
import com.example.parent.model.ChildSummary
import com.example.parent.ui.state.ScreenDataState
import com.example.parent.ui.theme.DemoBadge
import com.example.parent.ui.theme.GlassEmptyStateCard
import com.example.parent.ui.theme.GlassErrorStateCard
import com.example.parent.ui.theme.GlassLoadingStateList
import com.example.parent.ui.theme.LiquidGlassCard
import com.example.parent.ui.theme.LocalReduceMotion
import com.example.parent.ui.theme.LocalSemanticColors
import com.example.parent.ui.theme.StaggeredGlassEntrance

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
) {
    val reduceMotion = LocalReduceMotion.current
    val semantics = LocalSemanticColors.current

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier
            .fillMaxSize()
            .testTag("home_pull_refresh"),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.home_greeting),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                                .semantics { heading() },
                        )
                        DemoBadge()
                    }
                    Text(
                        text = stringResource(R.string.demo_mode_banner),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item {
                AnimatedContent(
                    targetState = childrenState,
                    transitionSpec = {
                        if (reduceMotion) {
                            fadeIn(androidx.compose.animation.core.snap()) togetherWith
                                fadeOut(androidx.compose.animation.core.snap())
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

                        ScreenDataState.Empty -> GlassEmptyStateCard(
                            icon = Icons.Rounded.FamilyRestroom,
                            title = stringResource(R.string.empty_children_title),
                            subtitle = stringResource(R.string.empty_children_subtitle),
                            testTag = "home_empty_state",
                        )

                        ScreenDataState.Error -> GlassErrorStateCard(
                            onRetry = onRetry,
                            cardTestTag = "home_error_state",
                            retryTestTag = "home_retry_button",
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
                                                FilterChip(
                                                    selected = selected,
                                                    onClick = { onSelectChild(index) },
                                                    label = {
                                                        Text(
                                                            text = "${summary.child.displayName(isHindi)} • ${summary.child.className}-${summary.child.section}",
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
                                    )
                                }

                                if (activeSummary != null) {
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
                                    }
                                    StaggeredGlassEntrance(index = 0) {
                                        SummaryGlassCard(
                                            title = stringResource(R.string.card_today_attendance),
                                            headline = todayText,
                                            subtitle = stringResource(
                                                R.string.monthly_percentage_format,
                                                attendance.percentage,
                                            ),
                                            icon = Icons.Rounded.CheckCircle,
                                            accentColor = attendanceAccent,
                                            testTag = "home_card_attendance",
                                            onClick = onOpenAttendance,
                                        )
                                    }

                                    val fees = activeSummary.feesSummary
                                    val feeHeadline = if (fees.pendingAmountInr > 0) {
                                        "₹${fees.pendingAmountInr}"
                                    } else {
                                        stringResource(R.string.no_pending_fees)
                                    }
                                    val feeSubtitle = if (fees.pendingAmountInr > 0) {
                                        stringResource(R.string.due_by_format, fees.dueDateLabel)
                                    } else {
                                        stringResource(R.string.tap_to_view)
                                    }
                                    StaggeredGlassEntrance(index = 1) {
                                        SummaryGlassCard(
                                            title = stringResource(R.string.card_pending_fees),
                                            headline = feeHeadline,
                                            subtitle = feeSubtitle,
                                            icon = Icons.Rounded.AccountBalanceWallet,
                                            accentColor = if (fees.pendingAmountInr > 0) {
                                                MaterialTheme.colorScheme.tertiary
                                            } else {
                                                semantics.present
                                            },
                                            testTag = "home_card_fees",
                                            onClick = onOpenFees,
                                        )
                                    }

                                    val latestNotice = activeSummary.latestNotices.firstOrNull()
                                    StaggeredGlassEntrance(index = 2) {
                                        SummaryGlassCard(
                                            title = stringResource(R.string.card_latest_notice),
                                            headline = if (latestNotice != null) {
                                                if (isHindi) latestNotice.titleHi else latestNotice.titleEn
                                            } else {
                                                stringResource(R.string.empty_notices_title)
                                            },
                                            subtitle = latestNotice?.dateLabel ?: stringResource(R.string.tap_to_view),
                                            icon = Icons.Rounded.Campaign,
                                            accentColor = MaterialTheme.colorScheme.primary,
                                            testTag = "home_card_notice",
                                            onClick = onOpenNotices,
                                        )
                                    }

                                    val event = activeSummary.upcomingEvent
                                    StaggeredGlassEntrance(index = 3) {
                                        SummaryGlassCard(
                                            title = stringResource(R.string.card_upcoming_event),
                                            headline = if (isHindi) event.titleHi else event.titleEn,
                                            subtitle = "${event.dateLabel} • ${if (isHindi) event.subtitleHi else event.subtitleEn}",
                                            icon = Icons.Rounded.Event,
                                            accentColor = MaterialTheme.colorScheme.secondary,
                                            testTag = "home_card_event",
                                            onClick = onOpenResults,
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
private fun SingleChildInfoCard(
    summary: ChildSummary,
    isHindi: Boolean,
) {
    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("single_child_card"),
        elevated = true,
        cornerRadius = 22.dp,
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
                    text = summary.child.displaySchool(isHindi),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(
                        R.string.class_section_format,
                        "${summary.child.className}-${summary.child.section}",
                        summary.child.rollNumber,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            DemoBadge()
        }
    }
}

@Composable
private fun SchoolMetaBannerCard(
    summary: ChildSummary,
    isHindi: Boolean,
) {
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
                    text = summary.child.displaySchool(isHindi),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(
                        R.string.class_section_format,
                        "${summary.child.className}-${summary.child.section}",
                        summary.child.rollNumber,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            DemoBadge()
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
                    DemoBadge()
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
