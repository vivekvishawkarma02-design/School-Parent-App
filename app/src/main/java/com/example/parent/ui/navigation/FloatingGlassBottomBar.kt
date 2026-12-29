package com.example.parent.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.parent.R
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.LocalVibrationEnabled
import com.example.parent.ui.design.performLightHapticIfEnabled
import com.example.parent.ui.theme.LocalAdBannerHeightDp
import com.example.parent.ui.theme.LocalGlassCapability
import com.example.parent.ui.theme.LocalGlassColors
import com.example.parent.ui.theme.LocalParentPatternArchSpec
import com.example.parent.ui.theme.LocalParentPatternPalette
import com.example.parent.ui.theme.LocalReduceMotion
import com.example.parent.ui.theme.ParentNavChrome
import com.example.parent.ui.theme.parentCardChrome
import com.example.parent.ui.theme.parentNavBarShape
import com.example.parent.ui.theme.parentNavIndicatorShape
import com.example.parent.ui.theme.rememberNavigationAndCutoutBottomInsets

/**
 * Total clearance above the navigation-bar inset reserved for the floating pill + 4dp ad gap:
 * 68dp bar height + 10dp bottom margin + 4dp gap = 82dp.
 */
val FLOATING_BOTTOM_BAR_CLEARANCE = 82.dp

/**
 * Bottom clearance exposed to scrollable screen lists and banners so content scrolls
 * beneath the transparent floating pill bar cleanly (`82.dp` when visible, `0.dp` when hidden).
 */
val LocalFloatingBottomBarClearance = compositionLocalOf { 0.dp }

data class FloatingBarItem(
    val id: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
    val badgeCount: Int = 0,
)

data class FloatingBarGeometry(
    val horizontalMargin: Dp,
    val bottomMargin: Dp,
    val cornerRadius: Dp,
    val height: Dp,
    val shadowElevation: Dp,
)

object FloatingBottomBarMetrics {
    const val INDICATOR_ANIM_DURATION_MS = DesignTokens.Motion.INDICATOR_MS
    val BAR_HEIGHT = 68.dp
    val CORNER_RADIUS = DesignTokens.Radius.floatingBottomBar
    val BOTTOM_MARGIN = 10.dp
    val AD_GAP = 4.dp
    val NARROW_HORIZONTAL_MARGIN = 12.dp
    val REGULAR_HORIZONTAL_MARGIN = 16.dp
    val CAPABLE_SHADOW = DesignTokens.Elevation.medium
    val FALLBACK_SHADOW = DesignTokens.Elevation.none

    fun compute(
        availableWidth: Dp,
        supportsGlass: Boolean,
    ): FloatingBarGeometry {
        val horizontalMargin = if (availableWidth < 360.dp) {
            NARROW_HORIZONTAL_MARGIN
        } else {
            REGULAR_HORIZONTAL_MARGIN
        }
        return FloatingBarGeometry(
            horizontalMargin = horizontalMargin,
            bottomMargin = BOTTOM_MARGIN,
            cornerRadius = CORNER_RADIUS,
            height = BAR_HEIGHT,
            shadowElevation = if (supportsGlass) CAPABLE_SHADOW else FALLBACK_SHADOW,
        )
    }

    fun formatBadgeText(count: Int): String? {
        if (count <= 0) return null
        return if (count > 99) "99+" else count.toString()
    }
}

@Composable
fun rememberIsImeVisible(): Boolean {
    val density = LocalDensity.current
    return WindowInsets.ime.getBottom(density) > 0
}

/**
 * Floating pill bottom navigation bar with a clean 24 dp radius container, hairline outline,
 * and soft shadow strictly beneath the bar itself on capable devices (zero fill/scrim/shadow band
 * around the bar or banner ad so scrolled content passes transparently underneath).
 */
@Composable
fun FloatingGlassBottomBar(
    items: List<FloatingBarItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    interactionBlocked: Boolean = false,
    @Suppress("UNUSED_PARAMETER") adClusterHeight: Dp = LocalAdBannerHeightDp.current,
) {
    if (items.isEmpty()) return

    val glass = LocalGlassColors.current
    val supportsGlass = LocalGlassCapability.current.supportsLiquidGlass
    val reduceMotion = LocalReduceMotion.current
    val vibrationEnabled = LocalVibrationEnabled.current
    val haptic = LocalHapticFeedback.current
    val safeSelectedIndex = selectedIndex.coerceIn(0, items.lastIndex)

    AnimatedVisibility(
        visible = visible,
        enter = if (reduceMotion) EnterTransition.None else fadeIn() + slideInVertically { it },
        exit = if (reduceMotion) ExitTransition.None else fadeOut() + slideOutVertically { it },
        modifier = modifier.fillMaxWidth(),
    ) {
        val bottomInset = rememberNavigationAndCutoutBottomInsets()

        val archOuterSpec = LocalParentPatternArchSpec.current
        val archOuterPalette = LocalParentPatternPalette.current
        val dockedBgMod = if (!archOuterSpec.floatingBottomBarPreferred) {
            Modifier.background(archOuterPalette.navBg)
        } else {
            Modifier
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .then(dockedBgMod)
                .windowInsetsPadding(bottomInset),
        ) {
            val archSpec = LocalParentPatternArchSpec.current
            val archPalette = LocalParentPatternPalette.current
            val baseGeometry = FloatingBottomBarMetrics.compute(
                availableWidth = maxWidth,
                supportsGlass = supportsGlass,
            )
            val geometry = if (archSpec.floatingBottomBarPreferred) {
                baseGeometry
            } else {
                baseGeometry.copy(
                    horizontalMargin = 0.dp,
                    bottomMargin = 0.dp,
                    shadowElevation = DesignTokens.Elevation.none,
                )
            }
            val pillShape = parentNavBarShape(archSpec)
            val indicatorShape = parentNavIndicatorShape(archSpec)

            val pillFillColor = if (supportsGlass && archSpec.supportsLiquidGlass) {
                glass.navBarFill
            } else {
                archPalette.navBg
            }
            val pillBorderColor = archPalette.border.copy(
                alpha = if (archSpec.supportsLiquidGlass) 0.55f else 0.9f
            )
            Surface(
                shape = pillShape,
                color = pillFillColor,
                contentColor = archPalette.textPrimary,
                border = BorderStroke(archSpec.borderWidthDp.dp, pillBorderColor),
                shadowElevation = if (archSpec.floatingBottomBarPreferred && archSpec.offsetShadowDp == 0f) geometry.shadowElevation else DesignTokens.Elevation.none,
                tonalElevation = DesignTokens.Elevation.none,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (archSpec.floatingBottomBarPreferred) Modifier.parentCardChrome(archSpec, archPalette) else Modifier)
                    .padding(
                        start = geometry.horizontalMargin,
                        end = geometry.horizontalMargin,
                        bottom = geometry.bottomMargin,
                    )
                    .height(geometry.height)
                    .testTag("floating_bottom_bar"),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 4.dp, vertical = 5.dp),
                ) {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val slotWidth = maxWidth / items.size.coerceAtLeast(1)
                    val animatedIndex by animateFloatAsState(
                        targetValue = safeSelectedIndex.toFloat(),
                        animationSpec = if (reduceMotion) {
                            snap()
                        } else {
                            tween(
                                durationMillis = FloatingBottomBarMetrics.INDICATOR_ANIM_DURATION_MS,
                                easing = FastOutSlowInEasing,
                            )
                        },
                        label = "floating_bar_indicator_index",
                    )

                    val isStripBottom = archSpec.navChrome == ParentNavChrome.LEDGER_DOCK ||
                        archSpec.navChrome == ParentNavChrome.FOLIO_TABS_BAR
                    val isStripTop = archSpec.navChrome == ParentNavChrome.SWISS_RULE_BAR ||
                        archSpec.navChrome == ParentNavChrome.HORIZON_NOTCH_BAR
                    val indicatorColor = if (isStripBottom || isStripTop) archPalette.primary else archPalette.navIndicator
                    val indicatorBorder = when (archSpec.navChrome) {
                        ParentNavChrome.COMIC_POP_DOCK -> archPalette.border
                        ParentNavChrome.CYBER_HUD_BAR -> archPalette.accentStripe
                        else -> lerp(archPalette.navIndicator, archPalette.primary, 0.32f)
                    }
                    val indicatorMod = when {
                        isStripBottom -> Modifier
                            .align(Alignment.BottomStart)
                            .offset(x = slotWidth * animatedIndex)
                            .width(slotWidth)
                            .height(3.dp)
                            .padding(horizontal = 8.dp)
                        isStripTop -> Modifier
                            .align(Alignment.TopStart)
                            .offset(x = slotWidth * animatedIndex)
                            .width(slotWidth)
                            .height(3.dp)
                            .padding(horizontal = 8.dp)
                        else -> Modifier
                            .align(Alignment.CenterStart)
                            .offset(x = slotWidth * animatedIndex)
                            .width(slotWidth)
                            .fillMaxHeight()
                            .padding(horizontal = 2.dp)
                    }

                    Box(
                        modifier = indicatorMod
                            .clip(indicatorShape)
                            .background(indicatorColor)
                            .then(
                                if (!isStripBottom && !isStripTop) {
                                    Modifier.border(
                                        if (archSpec.navChrome == ParentNavChrome.COMIC_POP_DOCK) 2.dp else 1.dp,
                                        indicatorBorder,
                                        indicatorShape
                                    )
                                } else Modifier
                            )
                            .testTag("parent_bottom_bar_indicator"),
                    )

                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        items.forEachIndexed { index, item ->
                            val isSelected = index == safeSelectedIndex
                            val badgeText = FloatingBottomBarMetrics.formatBadgeText(item.badgeCount)
                            val tabState = stringResource(
                                R.string.tab_position_state,
                                index + 1,
                                items.size,
                            )
                            val a11yDescription = if (badgeText != null) {
                                "${item.label}, $badgeText"
                            } else {
                                item.label
                            }

                            val tint = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .defaultMinSize(
                                        minWidth = DesignTokens.Touch.minTarget,
                                        minHeight = DesignTokens.Touch.minTarget,
                                    )
                                    .clip(indicatorShape)
                                    .clickable(
                                        enabled = !interactionBlocked,
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = ripple(bounded = true),
                                        onClick = {
                                            if (index != safeSelectedIndex) {
                                                performLightHapticIfEnabled(haptic, vibrationEnabled)
                                            }
                                            onSelect(index)
                                        },
                                    )
                                    .semantics(mergeDescendants = true) {
                                        role = Role.Tab
                                        selected = isSelected
                                        contentDescription = a11yDescription
                                        stateDescription = tabState
                                        if (interactionBlocked) {
                                            disabled()
                                        }
                                    }
                                    .testTag(item.testTag),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 2.dp, vertical = 2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                                ) {
                                    Box(
                                        modifier = Modifier.size(width = 36.dp, height = 24.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = null,
                                            tint = tint,
                                            modifier = Modifier.size(if (isSelected) 22.dp else 20.dp),
                                        )
                                        if (badgeText != null) {
                                            Surface(
                                                shape = RoundedCornerShape(DesignTokens.Radius.chip),
                                                color = MaterialTheme.colorScheme.error,
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .testTag("${item.testTag}_badge"),
                                            ) {
                                                Text(
                                                    text = badgeText,
                                                    color = MaterialTheme.colorScheme.onError,
                                                    fontSize = DesignTokens.TypeScale.badge,
                                                    lineHeight = DesignTokens.TypeScale.badgeLineHeight,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                                )
                                            }
                                        }
                                    }

                                    AutoFitTabLabel(
                                        text = item.label,
                                        selected = isSelected,
                                        color = tint,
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
private fun AutoFitTabLabel(
    text: String,
    selected: Boolean,
    color: Color,
) {
    val fontScale = LocalDensity.current.fontScale
    val maxLines = if (fontScale >= DesignTokens.Touch.TWO_LINE_TAB_FONT_SCALE) 2 else 1
    var fontSizeSp by remember(text, selected, maxLines) {
        mutableFloatStateOf(DesignTokens.TypeScale.label.value)
    }

    Text(
        text = text,
        color = color,
        fontSize = fontSizeSp.sp,
        lineHeight = (fontSizeSp * 1.15f).sp,
        letterSpacing = (-0.15).sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        textAlign = TextAlign.Center,
        maxLines = maxLines,
        softWrap = maxLines > 1,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { result ->
            if ((result.hasVisualOverflow || result.lineCount > maxLines) && fontSizeSp > 7.5f) {
                fontSizeSp = (fontSizeSp - 0.5f).coerceAtLeast(7.5f)
            }
        },
    )
}
