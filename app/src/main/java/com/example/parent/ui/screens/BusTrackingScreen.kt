package com.example.parent.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.parent.R
import com.example.parent.bus.BusBoardingMilestone
import com.example.parent.bus.BusLatLng
import com.example.parent.bus.BusLiveState
import com.example.parent.bus.BusShift
import com.example.parent.bus.BusTrackingEngine
import com.example.parent.bus.RouteCacheOrigin
import com.example.parent.bus.StopProgressStatus
import com.example.parent.bus.StopTimelineItem
import com.example.parent.data.ParentBusLiveFeed
import com.example.parent.data.ParentSuiteCloudSync
import com.example.parent.model.ChildSummary
import com.example.parent.model.ParentFeedbackCategory
import com.example.parent.ui.design.DesignStatusChip
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.InfoCard
import com.example.parent.ui.design.OfflineBanner
import com.example.parent.ui.design.PrimaryButton
import com.example.parent.ui.design.ScreenScaffold
import com.example.parent.ui.design.SecondaryButton
import com.example.parent.ui.state.BusTrackingUiState
import com.example.parent.ui.theme.AppTopHeader
import com.example.parent.ui.theme.LocalReduceMotion
import com.example.parent.ui.theme.LocalSemanticColors
import com.example.parent.ui.theme.StatusMessageBox
import com.example.parent.ui.theme.StatusTone
import com.example.parent.ui.theme.rememberStatusToneColors
import kotlin.math.max
import kotlin.math.min
import com.example.parent.model.i18n.parentUiStr

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BusTrackingScreen(
    uiState: BusTrackingUiState,
    isHindi: Boolean,
    onBack: () -> Unit,
    onSelectShift: (BusShift) -> Unit,
    onTapToContinue: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenMapsOverride: ((BusLatLng, String) -> Unit)? = null,
    isOffline: Boolean = false,
    onRetry: (() -> Unit)? = null,
    selectedChild: ChildSummary? = null,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val listState = rememberLazyListState()
    var showTransportDeskSheet by remember { mutableStateOf(false) }
    var freshnessTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(uiState.liveState) {
        if (uiState.liveState is BusLiveState.Live || uiState.liveState is BusLiveState.Stale) {
            while (true) {
                delay(30_000L)
                freshnessTick += 1
            }
        }
    }
    var busSuiteLiveFeed by remember(uiState.orgId, uiState.isDemoData) {
        mutableStateOf(ParentBusLiveFeed())
    }
    LaunchedEffect(uiState.orgId, uiState.isDemoData, uiState.isOnline) {
        if (uiState.orgId.isNotBlank() && !uiState.isDemoData && uiState.isOnline) {
            ParentSuiteCloudSync.fetchTransportAlertsAndCirculars(context, uiState.orgId).onSuccess { feed ->
                busSuiteLiveFeed = feed
            }
        }
    }
    val subtitle = listOf(uiState.busName, uiState.busNumber)
        .filter { it.isNotBlank() }
        .joinToString(" • ")
        .takeIf { it.isNotBlank() }

    ScreenScaffold(
        modifier = modifier.testTag("bus_tracking_screen"),
    ) { scrollBottomPadding ->
        Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            AppTopHeader(
                title = stringResource(R.string.bus_screen_title),
                subtitle = subtitle,
                titleStyle = MaterialTheme.typography.titleLarge,
                onBackClick = onBack,
                backButtonTestTag = "bus_back_button",
                showDemoBadge = uiState.isDemoData,
                applySystemTopInsets = true,
                headerTestTag = "bus_screen_header",
                horizontalPadding = 0.dp,
                topSpacingAfterInset = 0.dp,
                bottomSpacing = 4.dp,
            )
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("bus_sheet_list"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = scrollBottomPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "route_map_card") {
                BusRouteCanvasCard(
                    uiState = uiState,
                    isHindi = isHindi,
                    onOpenMaps = { coords, label ->
                        if (onOpenMapsOverride != null) {
                            onOpenMapsOverride(coords, label)
                        } else {
                            val encodedLabel = Uri.encode(label.ifBlank { uiState.busName.ifBlank { "School Bus" } })
                            val uri = Uri.parse("geo:${coords.lat},${coords.lng}?q=${coords.lat},${coords.lng}($encodedLabel)")
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (isOffline) {
                item(key = "offline_banner") {
                    OfflineBanner(isOffline = true, onRetry = onRetry)
                }
            }

                    item(key = "status_headline") {
                        BusStatusHeadlineCard(
                            uiState = uiState,
                            isHindi = isHindi,
                            onTapToContinue = onTapToContinue,
                            freshnessTick = freshnessTick,
                            onRetry = onRetry,
                        )
                    }

                    if (!uiState.isDemoData && uiState.orgId.isNotBlank() && busSuiteLiveFeed.alerts.isNotEmpty()) {
                        item(key = "live_driver_alerts") {
                            InfoCard(
                                elevated = false,
                                testTag = "bus_live_driver_alerts_card",
                            ) {
                                Text(
                                    text = stringResource(R.string.bus_driver_alerts_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
                                busSuiteLiveFeed.alerts.take(2).forEach { alert ->
                                    StatusMessageBox(
                                        tone = StatusTone.WARNING,
                                        message = "${alert.authorAlias}: ${alert.body}",
                                        icon = Icons.Rounded.WarningAmber,
                                    )
                                    Spacer(modifier = Modifier.height(DesignTokens.Spacing.xxs))
                                }
                            }
                        }
                    }

                    if (!uiState.isDemoData && uiState.orgId.isNotBlank() && busSuiteLiveFeed.circulars.isNotEmpty()) {
                        item(key = "emergency_circulars") {
                            InfoCard(
                                elevated = false,
                                testTag = "bus_emergency_circulars_card",
                            ) {
                                Text(
                                    text = stringResource(R.string.bus_emergency_circulars_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
                                busSuiteLiveFeed.circulars.take(2).forEach { circular ->
                                    StatusMessageBox(
                                        tone = StatusTone.INFO,
                                        message = "${circular.title}: ${circular.body}",
                                        icon = Icons.Rounded.Campaign,
                                    )
                                    Spacer(modifier = Modifier.height(DesignTokens.Spacing.xxs))
                                }
                            }
                        }
                    }

                    item(key = "boarding_and_shift") {
                        if (uiState.isContractV11Enabled) {
                            BusShiftBoardingCards(
                                childTransportShift = uiState.childTransportShift,
                                morningStatus = uiState.morningBoardingStatus,
                                eveningStatus = uiState.eveningBoardingStatus,
                                activeShift = uiState.activeShift,
                                onSelectShift = onSelectShift,
                                route = uiState.route,
                            )
                        } else {
                            BusBoardingAndShiftCard(
                                uiState = uiState,
                                isHindi = isHindi,
                                onSelectShift = onSelectShift,
                            )
                        }
                    }

                    item(key = "stops_header") {
                        val passedCount = uiState.stops.count {
                            it.status == StopProgressStatus.PASSED || it.status == StopProgressStatus.CURRENT
                        }
                        val totalStops = uiState.stops.size
                        val progressFrac = if (totalStops > 0) (passedCount.toFloat() / totalStops.toFloat()).coerceIn(0f, 1f) else 0f
                        Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.bus_route_stops_title, totalStops),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    softWrap = true,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = DesignTokens.Spacing.xs),
                                )
                                if (uiState.routeCacheOrigin == RouteCacheOrigin.CACHED_OFFLINE_SAVED) {
                                    DesignStatusChip(
                                        text = stringResource(R.string.bus_saved_route_chip),
                                        tone = StatusTone.INFO,
                                        testTag = "bus_saved_route_chip",
                                    )
                                } else if (totalStops > 0) {
                                    DesignStatusChip(
                                        text = "$passedCount/$totalStops",
                                        tone = if (passedCount == totalStops) StatusTone.SUCCESS else StatusTone.INFO,
                                        testTag = "bus_stops_progress_chip",
                                    )
                                }
                            }
                            if (totalStops > 0) {
                                LinearProgressIndicator(
                                    progress = { progressFrac },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("bus_stops_progress_bar"),
                                )
                            }
                        }
                    }

                    if (uiState.stops.size <= 1 && uiState.route == null) {
                        item(key = "route_fallback_note") {
                            StatusMessageBox(
                                tone = StatusTone.INFO,
                                message = stringResource(R.string.bus_route_fallback_note),
                                icon = Icons.Rounded.Info,
                                cornerRadius = DesignTokens.Radius.card,
                                testTag = "bus_route_fallback_note",
                            )
                        }
                    }

                    items(
                        items = uiState.stops,
                        key = { item -> "stop_${item.displayNumber}_${item.stop.stopId}_${item.stop.name}" },
                    ) { stopItem ->
                        BusStopStepperRow(
                            item = stopItem,
                            isHindi = isHindi,
                        )
                    }

                    item(key = "privacy_note") {
                        Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)) {
                            SecondaryButton(
                                text = parentUiStr(isHindi, "परिवहन डेस्क से संपर्क करें", "Contact Transport Desk"),
                                icon = Icons.Rounded.SupportAgent,
                                onClick = { showTransportDeskSheet = true },
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "bus_contact_transport_desk_button",
                            )
                            StatusMessageBox(
                                tone = StatusTone.NEUTRAL,
                                message = stringResource(R.string.bus_privacy_note),
                                icon = Icons.Rounded.Lock,
                                cornerRadius = DesignTokens.Radius.card,
                                testTag = "bus_privacy_note",
                            )
                        }
                    }
        }
        }
    }
    if (showTransportDeskSheet) {
        ParentFeedbackModalSheet(
            summary = selectedChild,
            isHindi = isHindi,
            initialCategory = ParentFeedbackCategory.TRANSPORT,
            onDismiss = { showTransportDeskSheet = false },
        )
    }
}

