package com.example.parent.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.parent.ui.navigation.LocalFloatingBottomBarClearance

/**
 * Total height currently occupied by the rounded banner ad card when visible/loading (0dp when collapsed).
 */
val LocalAdBannerHeightDp = compositionLocalOf { 0.dp }

/**
 * True when the outer navigation shell already subtracts the ad viewport reservation from
 * the scrollable container's bottom edge so screen scroll padding never double-counts ad height.
 */
val LocalAdBottomReservedByHost = compositionLocalOf { false }

val DEFAULT_SCROLL_BREATHING_GAP = 12.dp

/**
 * Shared scroll bottom clearance helper for every scrollable screen.
 * Computes: `floatingBarClearance + (adHeight when not already reserved by host) + extraGap`.
 */
@Composable
fun rememberScrollBottomPadding(
    extraGap: Dp = DEFAULT_SCROLL_BREATHING_GAP,
): Dp {
    val barClearance = LocalFloatingBottomBarClearance.current
    val adHeight = LocalAdBannerHeightDp.current
    val hostReservesAd = LocalAdBottomReservedByHost.current
    val effectiveAdClearance = if (hostReservesAd) 0.dp else adHeight
    return barClearance + effectiveAdClearance + extraGap
}
