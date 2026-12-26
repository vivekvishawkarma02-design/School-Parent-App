package com.example.parent.ui.screens

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.example.parent.R
import com.example.parent.bus.BusBoardingStatus
import com.example.parent.bus.BusLiveState
import com.example.parent.bus.BusLiveStatusCode
import com.example.parent.bus.BusLiveStatusNoteCode
import com.example.parent.bus.BusShift
import com.example.parent.bus.BusTrackingEngine
import com.example.parent.bus.ChildBusStatus
import com.example.parent.ui.design.DesignStatusChip
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.InfoCard
import com.example.parent.ui.theme.LocalReduceMotion
import com.example.parent.ui.theme.StatusMessageBox
import com.example.parent.ui.theme.StatusTone

internal data class BusLiveBannerSpec(
    val tone: StatusTone,
    @StringRes val titleRes: Int,
    @StringRes val messageRes: Int,
    val icon: ImageVector,
)

internal fun isLiveStateEndedByContract(
    liveState: BusLiveState,
    contractV11Enabled: Boolean,
): Boolean {
    if (liveState is BusLiveState.Ended) return true
    if (!contractV11Enabled) return false
    return when (liveState) {
        is BusLiveState.Live -> liveState.snapshot.statusCode == BusLiveStatusCode.ENDED
        is BusLiveState.Stale -> liveState.snapshot.statusCode == BusLiveStatusCode.ENDED
        else -> false
    }
}

/**
 * Resolves the optional Bus Contract v1.1 operational status banner.
 * Returns `null` for `RUNNING`, `null`, `ENDED` (rendered as a badge), and any stale/non-live state
 * so stale telemetry never displays an active alert banner.
 */
internal fun resolveBusLiveBannerSpec(liveState: BusLiveState): BusLiveBannerSpec? {
    val live = liveState as? BusLiveState.Live ?: return null
    val code = live.snapshot.statusCode ?: return null
    val note = live.snapshot.statusNoteCode
    return when (code) {
        BusLiveStatusCode.DELAYED -> {
            val messageRes = when (note) {
                BusLiveStatusNoteCode.TRAFFIC -> R.string.bus_live_note_traffic
                BusLiveStatusNoteCode.OTHER -> R.string.bus_live_note_other
                BusLiveStatusNoteCode.TYRE,
                BusLiveStatusNoteCode.ENGINE,
                null,
                -> R.string.bus_live_banner_delayed_default
            }
            BusLiveBannerSpec(
                tone = StatusTone.WARNING,
                titleRes = R.string.bus_live_banner_delayed_title,
                messageRes = messageRes,
                icon = Icons.Rounded.Schedule,
            )
        }
        BusLiveStatusCode.BREAKDOWN -> {
            val messageRes = when (note) {
                BusLiveStatusNoteCode.TYRE -> R.string.bus_live_note_tyre
                BusLiveStatusNoteCode.ENGINE -> R.string.bus_live_note_engine
                BusLiveStatusNoteCode.OTHER -> R.string.bus_live_note_other
                BusLiveStatusNoteCode.TRAFFIC,
                null,
                -> R.string.bus_live_banner_breakdown_default
            }
            BusLiveBannerSpec(
                tone = StatusTone.DANGER,
                titleRes = R.string.bus_live_banner_breakdown_title,
                messageRes = messageRes,
                icon = Icons.Rounded.WarningAmber,
            )
        }
        BusLiveStatusCode.ARRIVED -> BusLiveBannerSpec(
            tone = StatusTone.SUCCESS,
            titleRes = R.string.bus_live_banner_arrived_title,
            messageRes = R.string.bus_live_banner_arrived_subtitle,
            icon = Icons.Rounded.CheckCircle,
        )
        BusLiveStatusCode.RUNNING,
        BusLiveStatusCode.ENDED,
        -> null
    }
}

internal fun resolveVisibleBoardingShifts(childTransportShift: BusShift?): List<BusShift> {
    return when (childTransportShift) {
        BusShift.MORNING -> listOf(BusShift.MORNING)
        BusShift.EVENING -> listOf(BusShift.EVENING)
        BusShift.BOTH, null -> listOf(BusShift.MORNING, BusShift.EVENING)
    }
}

@Composable
internal fun BusLiveContractStatusSection(
    liveState: BusLiveState,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = LocalReduceMotion.current
    val enter = if (reduceMotion) {
        EnterTransition.None
    } else {
        fadeIn(animationSpec = tween(durationMillis = DesignTokens.Motion.TAB_SWITCH_MS, easing = DesignTokens.Motion.easing))
    }
    val exit = if (reduceMotion) {
        ExitTransition.None
    } else {
        fadeOut(animationSpec = tween(durationMillis = DesignTokens.Motion.INSTANT_MS, easing = DesignTokens.Motion.easing))
    }

    val ended = isLiveStateEndedByContract(liveState, contractV11Enabled = true)
    val bannerSpec = if (ended) null else resolveBusLiveBannerSpec(liveState)

    Column(modifier = modifier.fillMaxWidth()) {
        AnimatedVisibility(visible = ended, enter = enter, exit = exit) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
                DesignStatusChip(
                    text = stringResource(R.string.bus_live_ended_badge),
                    tone = StatusTone.NEUTRAL,
                    testTag = "bus_live_ended_badge",
                )
            }
        }
        AnimatedVisibility(visible = bannerSpec != null, enter = enter, exit = exit) {
            val spec = bannerSpec ?: return@AnimatedVisibility
            Column(modifier = Modifier.fillMaxWidth()) {
                Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
                StatusMessageBox(
                    tone = spec.tone,
                    title = stringResource(spec.titleRes),
                    message = stringResource(spec.messageRes),
                    icon = spec.icon,
                    cornerRadius = DesignTokens.Radius.card,
                    testTag = "bus_live_status_banner",
                )
            }
        }
    }
}

@Composable
internal fun BusShiftBoardingCards(
    childTransportShift: BusShift?,
    morningStatus: ChildBusStatus?,
    eveningStatus: ChildBusStatus?,
    activeShift: BusShift,
    onSelectShift: (BusShift) -> Unit,
    modifier: Modifier = Modifier,
    route: com.example.parent.bus.BusRoute? = null,
) {
    val visibleShifts = resolveVisibleBoardingShifts(childTransportShift)
    val showBoth = visibleShifts.size > 1
    val fontScale = LocalDensity.current.fontScale

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("bus_boarding_shift_card"),
        verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
    ) {
        Text(
            text = stringResource(R.string.bus_boarding_section_title),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        if (!showBoth) {
            val onlyShift = visibleShifts.first()
            val status = if (onlyShift == BusShift.EVENING) eveningStatus else morningStatus
            ShiftBoardingCardItem(
                shift = onlyShift,
                status = status,
                selected = false,
                onClick = null,
                route = route,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val stackVertically = maxWidth < DesignTokens.Touch.dialogSideMargin * 15 || fontScale >= 1.25f
                if (stackVertically) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                    ) {
                        visibleShifts.forEach { shift ->
                            val status = if (shift == BusShift.EVENING) eveningStatus else morningStatus
                            ShiftBoardingCardItem(
                                shift = shift,
                                status = status,
                                selected = activeShift == shift,
                                onClick = { onSelectShift(shift) },
                                route = route,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                    ) {
                        visibleShifts.forEach { shift ->
                            val status = if (shift == BusShift.EVENING) eveningStatus else morningStatus
                            ShiftBoardingCardItem(
                                shift = shift,
                                status = status,
                                selected = activeShift == shift,
                                onClick = { onSelectShift(shift) },
                                route = route,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShiftBoardingCardItem(
    shift: BusShift,
    status: ChildBusStatus?,
    selected: Boolean,
    onClick: (() -> Unit)?,
    route: com.example.parent.bus.BusRoute? = null,
    modifier: Modifier = Modifier,
) {
    val isEvening = shift == BusShift.EVENING
    val titleRes = if (isEvening) R.string.bus_shift_card_evening else R.string.bus_shift_card_morning
    val cardTag = if (isEvening) "bus_shift_card_evening" else "bus_shift_card_morning"
    val chipTag = if (isEvening) "bus_shift_chip_evening" else "bus_shift_chip_morning"
    val timeTag = if (isEvening) "bus_shift_time_evening" else "bus_shift_time_morning"
    val stopTag = if (isEvening) "bus_shift_stop_evening" else "bus_shift_stop_morning"

    val boardingState = status?.status ?: BusBoardingStatus.WAITING
    val (chipLabelRes, chipTone) = when (boardingState) {
        BusBoardingStatus.WAITING -> R.string.bus_boarding_waiting_v11 to StatusTone.NEUTRAL
        BusBoardingStatus.BOARDED -> R.string.bus_boarding_chip_boarded to StatusTone.INFO
        BusBoardingStatus.DROPPED -> R.string.bus_boarding_chip_dropped to StatusTone.SUCCESS
        BusBoardingStatus.ABSENT -> R.string.bus_boarding_chip_absent to StatusTone.WARNING
    }
    val eventEpochMs = when (boardingState) {
        BusBoardingStatus.DROPPED -> status?.droppedAtMs?.takeIf { it > 0L } ?: status?.boardedAtMs?.takeIf { it > 0L }
        BusBoardingStatus.BOARDED -> status?.boardedAtMs?.takeIf { it > 0L }
        BusBoardingStatus.WAITING,
        BusBoardingStatus.ABSENT,
        -> null
    }
    val formattedTime = eventEpochMs?.let { BusTrackingEngine.formatIstHhMm(it) }
    val eventStopOrder = when (boardingState) {
        BusBoardingStatus.DROPPED -> status?.droppedStopOrder ?: status?.boardedStopOrder
        BusBoardingStatus.BOARDED -> status?.boardedStopOrder
        BusBoardingStatus.WAITING,
        BusBoardingStatus.ABSENT,
        -> null
    }
    val resolvedRouteStopName = if (eventStopOrder != null && route != null) {
        route.stopsForShift(shift).firstOrNull { it.order == eventStopOrder }?.name?.trim().orEmpty()
    } else {
        ""
    }
    val boardingStopLabel = resolvedRouteStopName
        .ifBlank { status?.stopName?.trim().orEmpty() }
        .ifBlank {
            eventStopOrder?.let { order ->
                stringResource(R.string.bus_boarding_stop_order_format, order)
            }.orEmpty()
        }

    InfoCard(
        modifier = modifier.defaultMinSize(minHeight = DesignTokens.Touch.minTarget),
        elevated = selected,
        contentPadding = PaddingValues(DesignTokens.Spacing.sm),
        onClick = onClick,
        testTag = cardTag,
    ) {
        Text(
            text = stringResource(titleRes),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
        DesignStatusChip(
            text = stringResource(chipLabelRes),
            tone = chipTone,
            testTag = chipTag,
        )
        if (!formattedTime.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(DesignTokens.Spacing.xxs))
            Text(
                text = formattedTime,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag(timeTag),
            )
        }
        if (boardingStopLabel.isNotBlank()) {
            Spacer(modifier = Modifier.height(DesignTokens.Spacing.xxs))
            Text(
                text = boardingStopLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = if (LocalDensity.current.fontScale >= 1.5f) 2 else 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag(stopTag),
            )
        }
    }
}
