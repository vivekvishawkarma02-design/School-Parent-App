package com.example.parent.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.parent.R
import com.example.parent.model.AttendanceStatus
import com.example.parent.model.ChildSummary
import com.example.parent.ui.theme.DemoBadge
import com.example.parent.ui.theme.LiquidGlassCard
import com.example.parent.ui.theme.PresentEmerald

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
) {
    val activeSummary = children.getOrNull(selectedChildIndex)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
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
                        modifier = Modifier.weight(1f),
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

        if (children.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.select_child_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        itemsIndexed(children) { index, summary ->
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
                                    borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("child_chip_${summary.child.id}"),
                            )
                        }
                    }
                }
            }
        }

        if (activeSummary != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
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
                                text = activeSummary.child.displaySchool(isHindi),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(
                                    R.string.class_section_format,
                                    "${activeSummary.child.className}-${activeSummary.child.section}",
                                    activeSummary.child.rollNumber,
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

            item {
                val attendance = activeSummary.attendanceSummary
                val todayText = when (attendance.todayStatus) {
                    AttendanceStatus.PRESENT -> stringResource(R.string.status_present)
                    AttendanceStatus.ABSENT -> stringResource(R.string.status_absent)
                    AttendanceStatus.LEAVE -> stringResource(R.string.status_leave)
                    AttendanceStatus.HOLIDAY -> stringResource(R.string.status_holiday)
                }
                SummaryGlassCard(
                    title = stringResource(R.string.card_today_attendance),
                    headline = todayText,
                    subtitle = stringResource(R.string.monthly_percentage_format, attendance.percentage),
                    icon = Icons.Rounded.CheckCircle,
                    accentColor = PresentEmerald,
                    testTag = "home_card_attendance",
                    onClick = onOpenAttendance,
                )
            }

            item {
                val fees = activeSummary.feesSummary
                val headline = if (fees.pendingAmountInr > 0) {
                    "₹${fees.pendingAmountInr}"
                } else {
                    stringResource(R.string.no_pending_fees)
                }
                val subtitle = if (fees.pendingAmountInr > 0) {
                    stringResource(R.string.due_by_format, fees.dueDateLabel)
                } else {
                    stringResource(R.string.tap_to_view)
                }
                SummaryGlassCard(
                    title = stringResource(R.string.card_pending_fees),
                    headline = headline,
                    subtitle = subtitle,
                    icon = Icons.Rounded.AccountBalanceWallet,
                    accentColor = MaterialTheme.colorScheme.tertiary,
                    testTag = "home_card_fees",
                    onClick = onOpenFees,
                )
            }

            item {
                val latestNotice = activeSummary.latestNotices.firstOrNull()
                SummaryGlassCard(
                    title = stringResource(R.string.card_latest_notice),
                    headline = if (latestNotice != null) {
                        if (isHindi) latestNotice.titleHi else latestNotice.titleEn
                    } else {
                        "—"
                    },
                    subtitle = latestNotice?.dateLabel ?: stringResource(R.string.tap_to_view),
                    icon = Icons.Rounded.Campaign,
                    accentColor = MaterialTheme.colorScheme.primary,
                    testTag = "home_card_notice",
                    onClick = onOpenNotices,
                )
            }

            item {
                val event = activeSummary.upcomingEvent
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
                color = accentColor.copy(alpha = 0.16f),
                modifier = Modifier.size(48.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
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
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f, fill = false),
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
