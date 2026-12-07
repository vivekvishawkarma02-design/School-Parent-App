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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.parent.R
import com.example.parent.ui.theme.LocalGlassCapability
import com.example.parent.ui.theme.LocalGlassColors
import com.example.parent.ui.theme.LocalReduceMotion
import com.example.parent.ui.theme.rememberNavigationAndCutoutBottomInsets

val FLOATING_BOTTOM_BAR_CLEARANCE = 84.dp

/**
 * Bottom clearance exposed to scrollable screen lists and banners so content scrolls
 * above the floating glass pill bar cleanly (`84.dp` when visible, `0.dp` when hidden).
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
    const val INDICATOR_ANIM_DURATION_MS = 280
    val BAR_HEIGHT = 68.dp
    val CORNER_RADIUS = 28.dp
    val BOTTOM_MARGIN = 10.dp
    val BOTTOM_SCRIM_HEIGHT = 100.dp
    val NARROW_HORIZONTAL_MARGIN = 12.dp
    val REGULAR_HORIZONTAL_MARGIN = 16.dp
    val CAPABLE_SHADOW = 6.dp
    val FALLBACK_SHADOW = 0.dp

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
 * Floating pill bottom navigation bar with liquid-glass styling on capable phones
 * and crisp opaque fallback on low-RAM / older devices.
 */
@Composable
fun FloatingGlassBottomBar(
    items: List<FloatingBarItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    interactionBlocked: Boolean = false,
) {
    if (items.isEmpty()) return

    val glass = LocalGlassColors.current
    val supportsGlass = LocalGlassCapability.current.supportsLiquidGlass
    val reduceMotion = LocalReduceMotion.current
    val safeSelectedIndex = selectedIndex.coerceIn(0, items.lastIndex)

    AnimatedVisibility(
        visible = visible,
        enter = if (reduceMotion) EnterTransition.None else fadeIn() + slideInVertically { it },
        exit = if (reduceMotion) ExitTransition.None else fadeOut() + slideOutVertically { it },
        modifier = modifier.fillMaxWidth(),
    ) {
        val density = LocalDensity.current
        val bottomInset = rememberNavigationAndCutoutBottomInsets()
        val bottomInsetDp = with(density) { bottomInset.getBottom(density).toDp() }
        val bgColor = MaterialTheme.colorScheme.background

        Box(modifier = Modifier.fillMaxWidth()) {
            // Soft bottom vertical gradient scrim behind floating pill so list items fade cleanly
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(FloatingBottomBarMetrics.BOTTOM_SCRIM_HEIGHT + bottomInsetDp)
                    .background(
                        brush = Brush.verticalGradient(
                            colorStops = arrayOf(
                                0f to Color.Transparent,
                                0.36f to bgColor.copy(alpha = 0.62f),
                                1f to bgColor.copy(alpha = 0.94f),
                            ),
                        ),
                    )
                    .clearAndSetSemantics { this.testTag = "floating_bottom_bar_scrim" },
            )

            BoxWithConstraints(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(bottomInset),
            ) {
                val geometry = FloatingBottomBarMetrics.compute(
                    availableWidth = maxWidth,
                    supportsGlass = supportsGlass,
                )
                val pillShape = RoundedCornerShape(geometry.cornerRadius)

                val backgroundBrush = if (supportsGlass) {
                    Brush.verticalGradient(
                        colors = listOf(
                            glass.navBarFill,
                            glass.navBarFill.copy(alpha = 0.94f),
                        ),
                    )
                } else {
                    val solid = MaterialTheme.colorScheme.surfaceContainerHigh
                    Brush.verticalGradient(colors = listOf(solid, solid))
                }

                val borderBrush = if (supportsGlass) {
                    Brush.verticalGradient(
                        colors = listOf(glass.borderTop, glass.borderBottom),
                    )
                } else {
                    val outline = MaterialTheme.colorScheme.outlineVariant
                    Brush.verticalGradient(colors = listOf(outline, outline))
                }

                val shadowModifier = if (supportsGlass && geometry.shadowElevation > 0.dp) {
                    Modifier.shadow(
                        elevation = geometry.shadowElevation,
                        shape = pillShape,
                        ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                        spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                    )
                } else {
                    Modifier
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = geometry.horizontalMargin,
                            end = geometry.horizontalMargin,
                            bottom = geometry.bottomMargin,
                        )
                        .then(shadowModifier)
                        .height(geometry.height)
                        .clip(pillShape)
                        .background(brush = backgroundBrush, shape = pillShape)
                        .border(width = 1.dp, brush = borderBrush, shape = pillShape)
                        .testTag("floating_bottom_bar")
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

                    val indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(
                        alpha = if (supportsGlass) 0.78f else 0.96f,
                    )
                    val indicatorBorder = MaterialTheme.colorScheme.primary.copy(
                        alpha = if (supportsGlass) 0.28f else 0.35f,
                    )

                    // Sliding pill indicator (LayoutDirection-aware via Alignment.CenterStart + offset)
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .offset(x = slotWidth * animatedIndex)
                            .width(slotWidth)
                            .fillMaxHeight()
                            .padding(horizontal = 2.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(indicatorColor)
                            .border(1.dp, indicatorBorder, RoundedCornerShape(22.dp))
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
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .clip(RoundedCornerShape(22.dp))
                                    .clickable(
                                        enabled = !interactionBlocked,
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = androidx.compose.material3.ripple(bounded = true),
                                        onClick = { onSelect(index) },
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
                                        modifier = Modifier.size(width = 36.dp, height = 26.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = null,
                                            tint = tint,
                                            modifier = Modifier.size(if (isSelected) 24.dp else 20.dp),
                                        )
                                        if (badgeText != null) {
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = MaterialTheme.colorScheme.error,
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .testTag("${item.testTag}_badge"),
                                            ) {
                                                Text(
                                                    text = badgeText,
                                                    color = MaterialTheme.colorScheme.onError,
                                                    fontSize = 9.sp,
                                                    lineHeight = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                                )
                                            }
                                        }
                                    }

                                    AutoFitSingleLineTabLabel(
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
private fun AutoFitSingleLineTabLabel(
    text: String,
    selected: Boolean,
    color: androidx.compose.ui.graphics.Color,
) {
    val baseSizeSp = 11f
    var fontSizeSp by remember(text, selected) { mutableStateOf(baseSizeSp) }

    Text(
        text = text,
        color = color,
        fontSize = fontSizeSp.sp,
        lineHeight = (fontSizeSp + 2f).sp,
        letterSpacing = (-0.15).sp,
        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
        textAlign = TextAlign.Center,
        maxLines = 1,
        softWrap = false,
        onTextLayout = { result ->
            if (result.hasVisualOverflow && fontSizeSp > 7.5f) {
                fontSizeSp = (fontSizeSp - 0.5f).coerceAtLeast(7.5f)
            }
        },
    )
}
