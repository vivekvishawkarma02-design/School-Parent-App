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

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val mapCardHeight = (maxHeight * 0.44f).coerceIn(190.dp, 310.dp)
            Column(modifier = Modifier.fillMaxSize()) {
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(mapCardHeight)
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                )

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
                            StatusMessageBox(
                                tone = StatusTone.NEUTRAL,
                                message = stringResource(R.string.bus_privacy_note),
                                icon = Icons.Rounded.Lock,
                                cornerRadius = DesignTokens.Radius.card,
                                testTag = "bus_privacy_note",
                            )
                            SecondaryButton(
                                text = parentUiStr(isHindi, "परिवहन डेस्क से संपर्क करें", "Contact Transport Desk"),
                                icon = Icons.Rounded.SupportAgent,
                                onClick = { showTransportDeskSheet = true },
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "bus_contact_transport_desk_button",
                            )
                        }
                    }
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BusRouteCanvasCard(
    uiState: BusTrackingUiState,
    isHindi: Boolean,
    onOpenMaps: (BusLatLng, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = LocalReduceMotion.current
    val colorScheme = MaterialTheme.colorScheme
    val semantics = LocalSemanticColors.current

    val endedByContract = isLiveStateEndedByContract(uiState.liveState, uiState.isContractV11Enabled)
    val liveSnapshot = if (endedByContract) {
        null
    } else {
        when (val state = uiState.liveState) {
            is BusLiveState.Live -> state.snapshot
            is BusLiveState.Stale -> state.snapshot
            else -> null
        }
    }
    val targetLatLng = liveSnapshot?.toLatLngOrNull()
    val targetHeading = (liveSnapshot?.headingDeg ?: 0.0).toFloat()

    var previousPos by remember { mutableStateOf(targetLatLng) }
    var currentPos by remember { mutableStateOf(targetLatLng) }
    var previousHeading by remember { mutableFloatStateOf(targetHeading) }
    var currentHeading by remember { mutableFloatStateOf(targetHeading) }
    val animProgress = remember { Animatable(1f) }

    LaunchedEffect(targetLatLng, targetHeading) {
        if (targetLatLng == null) {
            previousPos = null
            currentPos = null
            animProgress.snapTo(1f)
        } else {
            val startPos = currentPos ?: targetLatLng
            val startHdg = currentHeading
            previousPos = startPos
            currentPos = targetLatLng
            previousHeading = startHdg
            currentHeading = targetHeading
            if (reduceMotion || startPos == targetLatLng) {
                animProgress.snapTo(1f)
            } else {
                animProgress.snapTo(0f)
                animProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 2_000, easing = LinearEasing),
                )
            }
        }
    }

    val interpolatedBusPos = remember(previousPos, currentPos, animProgress.value) {
        val from = previousPos
        val to = currentPos
        if (from != null && to != null) {
            BusTrackingEngine.interpolateLatLng(from, to, animProgress.value)
        } else {
            to
        }
    }
    val interpolatedHeading = remember(previousHeading, currentHeading, animProgress.value) {
        BusTrackingEngine.interpolateHeadingDeg(previousHeading, currentHeading, animProgress.value)
    }

    val coordStops = remember(uiState.stops) {
        uiState.stops.filter { it.stop.hasCoordinates }
    }
    val hasPolyline = uiState.polyline.size >= 2

    Surface(
        shape = RoundedCornerShape(DesignTokens.Radius.card),
        color = colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, colorScheme.outlineVariant),
        modifier = modifier.testTag("bus_route_map_card"),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (hasPolyline) {
                val gridColor = colorScheme.outlineVariant.copy(alpha = 0.28f)
                val routeUpcomingColor = colorScheme.primary.copy(alpha = 0.45f)
                val routePassedColor = semantics.present
                val stopDotColor = colorScheme.primary
                val childHaloColor = colorScheme.tertiary
                val busMarkerColor = colorScheme.primary
                val busCenterColor = colorScheme.onPrimary
                val accuracyColor = colorScheme.primary.copy(alpha = 0.16f)

                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp)
                        .testTag("bus_route_canvas"),
                ) {
                    val stepX = size.width / 4f
                    val stepY = size.height / 4f
                    for (i in 1..3) {
                        drawLine(
                            color = gridColor,
                            start = Offset(stepX * i, 0f),
                            end = Offset(stepX * i, size.height),
                            strokeWidth = 1.dp.toPx(),
                        )
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, stepY * i),
                            end = Offset(size.width, stepY * i),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }

                    val allPts = buildList {
                        coordStops.forEach { it.stop.toLatLngOrNull()?.let { pt -> add(pt) } }
                        interpolatedBusPos?.let { add(it) }
                    }
                    if (allPts.isEmpty()) return@Canvas

                    var minLat = Double.POSITIVE_INFINITY
                    var maxLat = Double.NEGATIVE_INFINITY
                    var minLng = Double.POSITIVE_INFINITY
                    var maxLng = Double.NEGATIVE_INFINITY
                    allPts.forEach { pt ->
                        minLat = min(minLat, pt.lat)
                        maxLat = max(maxLat, pt.lat)
                        minLng = min(minLng, pt.lng)
                        maxLng = max(maxLng, pt.lng)
                    }
                    val latSpan = max(maxLat - minLat, 0.004)
                    val lngSpan = max(maxLng - minLng, 0.004)
                    val pad = 12.dp.toPx()
                    val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
                    val usableH = (size.height - pad * 2f).coerceAtLeast(1f)

                    fun project(pt: BusLatLng): Offset {
                        val x = pad + (((pt.lng - minLng) / lngSpan).toFloat() * usableW)
                        val y = pad + ((1f - ((pt.lat - minLat) / latSpan).toFloat()) * usableH)
                        return Offset(x, y)
                    }

                    val routePath = Path()
                    val passedPath = Path()
                    var startedRoute = false
                    var startedPassed = false
                    coordStops.forEach { item ->
                        val pt = item.stop.toLatLngOrNull() ?: return@forEach
                        val off = project(pt)
                        if (!startedRoute) {
                            routePath.moveTo(off.x, off.y)
                            startedRoute = true
                        } else {
                            routePath.lineTo(off.x, off.y)
                        }
                        if (item.status == StopProgressStatus.PASSED || item.status == StopProgressStatus.CURRENT) {
                            if (!startedPassed) {
                                passedPath.moveTo(off.x, off.y)
                                startedPassed = true
                            } else {
                                passedPath.lineTo(off.x, off.y)
                            }
                        }
                    }

                    drawPath(
                        path = routePath,
                        color = routeUpcomingColor,
                        style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                    if (startedPassed) {
                        drawPath(
                            path = passedPath,
                            color = routePassedColor,
                            style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )
                    }

                    coordStops.forEach { item ->
                        val pt = item.stop.toLatLngOrNull() ?: return@forEach
                        val off = project(pt)
                        if (item.isChildStop) {
                            drawCircle(
                                color = childHaloColor.copy(alpha = 0.24f),
                                radius = 14.dp.toPx(),
                                center = off,
                            )
                            drawCircle(
                                color = childHaloColor,
                                radius = 7.dp.toPx(),
                                center = off,
                            )
                        } else {
                            val dotColor = if (item.status == StopProgressStatus.PASSED) {
                                routePassedColor
                            } else {
                                stopDotColor
                            }
                            drawCircle(
                                color = dotColor,
                                radius = 5.dp.toPx(),
                                center = off,
                            )
                        }
                    }

                    interpolatedBusPos?.let { busPt ->
                        val busOffset = project(busPt)
                        val acc = liveSnapshot?.accuracyM
                        if (acc != null && acc in 1.0..200.0) {
                            val radiusDp = (acc / 8.0).toFloat().coerceIn(14f, 34f)
                            drawCircle(
                                color = accuracyColor,
                                radius = radiusDp.dp.toPx(),
                                center = busOffset,
                            )
                        }
                        rotate(degrees = interpolatedHeading, pivot = busOffset) {
                            val r = 11.dp.toPx()
                            val arrow = Path().apply {
                                moveTo(busOffset.x, busOffset.y - r)
                                lineTo(busOffset.x + r * 0.78f, busOffset.y + r * 0.72f)
                                lineTo(busOffset.x, busOffset.y + r * 0.36f)
                                lineTo(busOffset.x - r * 0.78f, busOffset.y + r * 0.72f)
                                close()
                            }
                            drawPath(arrow, color = busMarkerColor)
                        }
                        drawCircle(
                            color = busCenterColor,
                            radius = 3.5.dp.toPx(),
                            center = busOffset,
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DirectionsBus,
                        contentDescription = null,
                        tint = colorScheme.primary,
                        modifier = Modifier.size(34.dp),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.bus_no_map_coords_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Bottom overlay bar inside route graphic: shift badge + Open in Google Maps button
            FlowRow(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                DesignStatusChip(
                    text = if (uiState.activeShift == BusShift.EVENING) {
                        stringResource(R.string.bus_shift_evening)
                    } else {
                        stringResource(R.string.bus_shift_morning)
                    },
                    tone = StatusTone.INFO,
                )

                val rawLiveCoord = when (val state = uiState.liveState) {
                    is BusLiveState.Live -> state.snapshot.toLatLngOrNull()
                    is BusLiveState.Stale -> state.snapshot.toLatLngOrNull()
                    else -> null
                }
                val mapsTarget = if (endedByContract && rawLiveCoord != null && uiState.googleMapsTarget == rawLiveCoord) {
                    uiState.childStopIndex?.let { uiState.stops.getOrNull(it)?.stop?.toLatLngOrNull() }
                } else {
                    uiState.googleMapsTarget
                }
                if (mapsTarget != null) {
                    SecondaryButton(
                        text = stringResource(R.string.bus_open_in_maps_button),
                        onClick = {
                            val label = uiState.childStopName.ifBlank { uiState.busName }
                            onOpenMaps(mapsTarget, label)
                        },
                        icon = Icons.AutoMirrored.Rounded.OpenInNew,
                        testTag = "bus_open_maps_button",
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BusStatusHeadlineCard(
    uiState: BusTrackingUiState,
    isHindi: Boolean,
    onTapToContinue: () -> Unit,
    freshnessTick: Int = 0,
    onRetry: (() -> Unit)? = null,
) {
    // freshnessTick triggers recomposition every 30s so live/stale age badges stay honest
    val tickDeltaMin = freshnessTick / 2
    val endedByContract = isLiveStateEndedByContract(uiState.liveState, uiState.isContractV11Enabled)
    val (headline, subtitle, tone) = when (val state = uiState.liveState) {
        is BusLiveState.Live -> if (endedByContract) {
            Triple(stringResource(R.string.bus_status_ended_title), "", StatusTone.NEUTRAL)
        } else {
            val etaLabel = BusTrackingEngine.formatEtaLabel(state.eta, isHindi)
            val distLabel = BusTrackingEngine.formatRemainingDistance(state.eta.remainingDistanceMeters, isHindi)
            val updatedLabel = BusTrackingEngine.formatUpdatedAgo(
                ageMinutes = state.ageMinutes + tickDeltaMin,
                unknown = state.updatedAgoUnknown,
                isHindi = isHindi,
            )
            val combinedSub = listOf(distLabel, updatedLabel)
                .filter { it.isNotBlank() }
                .joinToString(" • ")
            Triple(etaLabel, combinedSub, StatusTone.SUCCESS)
        }
        is BusLiveState.Stale -> if (endedByContract) {
            Triple(stringResource(R.string.bus_status_ended_title), "", StatusTone.NEUTRAL)
        } else {
            val etaLabel = BusTrackingEngine.formatEtaLabel(state.eta, isHindi)
            val staleSub = stringResource(R.string.bus_status_stale_subtitle, state.ageMinutes + tickDeltaMin)
            Triple(
                "${stringResource(R.string.bus_status_stale_title)} • $etaLabel",
                staleSub,
                StatusTone.WARNING,
            )
        }
        is BusLiveState.WaitingNotStarted -> {
            val sub = if (state.scheduledTime.isNotBlank()) {
                stringResource(R.string.bus_status_waiting_scheduled_format, state.scheduledTime)
            } else {
                ""
            }
            Triple(stringResource(R.string.bus_status_waiting_title), sub, StatusTone.INFO)
        }
        is BusLiveState.Ended -> {
            val sub = state.endedMinutesAgo?.let { mins ->
                stringResource(R.string.bus_status_ended_ago_format, mins)
            }.orEmpty()
            Triple(stringResource(R.string.bus_status_ended_title), sub, StatusTone.NEUTRAL)
        }
        is BusLiveState.Denied -> Triple(
            stringResource(R.string.bus_status_denied_title),
            stringResource(R.string.bus_status_denied_subtitle, state.errorCode.code),
            StatusTone.DANGER,
        )
        BusLiveState.NotAvailable -> Triple(
            stringResource(R.string.bus_status_not_available_title),
            stringResource(R.string.bus_status_not_available_subtitle),
            StatusTone.NEUTRAL,
        )
    }

    val toneColors = rememberStatusToneColors(tone)

    InfoCard(
        modifier = Modifier.fillMaxWidth(),
        elevated = true,
        testTag = "bus_status_headline_card",
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = toneColors.containerColor,
                border = BorderStroke(1.dp, toneColors.borderColor),
                modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (tone == StatusTone.DANGER) Icons.Rounded.WarningAmber else Icons.Rounded.DirectionsBus,
                        contentDescription = null,
                        tint = toneColors.onContainerColor,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = headline,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("bus_status_headline_text"),
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("bus_status_subtitle_text"),
                    )
                }
            }
        }

        if (!endedByContract && (uiState.liveState is BusLiveState.Live || uiState.liveState is BusLiveState.Stale)) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.bus_eta_approximate_note),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (uiState.isContractV11Enabled) {
            BusLiveContractStatusSection(liveState = uiState.liveState)
        }

        if (uiState.listenTimedOut) {
            Spacer(modifier = Modifier.height(10.dp))
            StatusMessageBox(
                tone = StatusTone.WARNING,
                message = stringResource(R.string.bus_listen_timeout_note),
                icon = Icons.Rounded.Schedule,
                cornerRadius = DesignTokens.Radius.card,
                testTag = "bus_timeout_banner",
            )
            Spacer(modifier = Modifier.height(8.dp))
            PrimaryButton(
                text = stringResource(R.string.bus_tap_to_continue_button),
                onClick = onTapToContinue,
                icon = Icons.Rounded.PlayArrow,
                modifier = Modifier.fillMaxWidth(),
                testTag = "bus_tap_continue_button",
            )
        } else if (onRetry != null && !endedByContract && (uiState.liveState is BusLiveState.Stale || uiState.liveState is BusLiveState.Denied)) {
            Spacer(modifier = Modifier.height(8.dp))
            SecondaryButton(
                text = parentUiStr(isHindi, "स्थिति रिफ़्रेश करें", "Refresh Live Status"),
                icon = Icons.Rounded.Refresh,
                onClick = onRetry,
                modifier = Modifier.fillMaxWidth(),
                testTag = "bus_manual_refresh_button",
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BusBoardingAndShiftCard(
    uiState: BusTrackingUiState,
    isHindi: Boolean,
    onSelectShift: (BusShift) -> Unit,
) {
    InfoCard(
        modifier = Modifier.fillMaxWidth(),
        testTag = "bus_boarding_shift_card",
    ) {
        Text(
            text = stringResource(R.string.bus_boarding_section_title),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            uiState.boardingTimeline.forEachIndexed { idx, milestone ->
                BoardingMilestoneChip(milestone = milestone, isHindi = isHindi, index = idx)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(BusShift.MORNING, BusShift.EVENING).forEach { shift ->
                val selected = uiState.activeShift == shift
                val label = if (shift == BusShift.MORNING) {
                    stringResource(R.string.bus_shift_morning)
                } else {
                    stringResource(R.string.bus_shift_evening)
                }
                val tag = if (shift == BusShift.MORNING) "bus_shift_morning" else "bus_shift_evening"
                FilterChip(
                    selected = selected,
                    onClick = { onSelectShift(shift) },
                    label = { Text(label) },
                    shape = RoundedCornerShape(DesignTokens.Radius.md),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag(tag),
                )
            }
        }
    }
}

@Composable
private fun BoardingMilestoneChip(
    milestone: BusBoardingMilestone,
    isHindi: Boolean,
    index: Int,
) {
    val label = parentUiStr(isHindi, milestone.labelHi, milestone.labelEn)
    val text = if (milestone.timeIst.isNotBlank()) "$label ${milestone.timeIst}" else label
    DesignStatusChip(
        text = text,
        tone = if (milestone.completed) StatusTone.SUCCESS else StatusTone.NEUTRAL,
        testTag = "bus_boarding_milestone_$index",
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BusStopStepperRow(
    item: StopTimelineItem,
    isHindi: Boolean,
) {
    val (tone, statusLabelRes) = when (item.status) {
        StopProgressStatus.PASSED -> StatusTone.SUCCESS to R.string.bus_stop_status_passed
        StopProgressStatus.CURRENT -> StatusTone.INFO to R.string.bus_stop_status_current
        StopProgressStatus.UPCOMING -> StatusTone.NEUTRAL to R.string.bus_stop_status_upcoming
    }
    val toneColors = rememberStatusToneColors(tone)

    InfoCard(
        modifier = Modifier.fillMaxWidth(),
        elevated = item.isChildStop || item.status == StopProgressStatus.CURRENT,
        testTag = "bus_stop_row_${item.displayNumber}",
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = toneColors.containerColor,
                border = BorderStroke(1.dp, toneColors.borderColor),
                modifier = Modifier.size(34.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (item.status == StopProgressStatus.PASSED) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = toneColors.onContainerColor,
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        Text(
                            text = item.displayNumber.toString(),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = toneColors.onContainerColor,
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = item.stop.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (item.isChildStop) FontWeight.Bold else FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    DesignStatusChip(
                        text = stringResource(statusLabelRes),
                        tone = tone,
                    )
                    if (item.isChildStop) {
                        DesignStatusChip(
                            text = stringResource(R.string.bus_your_child_stop_badge),
                            tone = StatusTone.WARNING,
                            testTag = "bus_child_stop_badge",
                        )
                    }
                }
            }

            if (item.stop.scheduledTime.isNotBlank()) {
                Text(
                    text = item.stop.scheduledTime,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
