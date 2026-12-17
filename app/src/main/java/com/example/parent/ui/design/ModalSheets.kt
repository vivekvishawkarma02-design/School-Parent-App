package com.example.parent.ui.design

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.parent.R
import com.example.parent.model.ChildSummary
import com.example.parent.ui.theme.ParentDisplayFormatters
import com.example.parent.ui.theme.rememberNavigationAndCutoutBottomInsets

/**
 * Modal bottom sheet for long forms: pinned title, single scrolling body, and a transparent
 * action row padded by navigationBars + IME + 16 dp with no hard clip line.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormModalSheet(
    title: String,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    testTag: String = "form_modal_sheet",
    actions: (@Composable RowScope.() -> Unit)? = null,
    body: @Composable ColumnScope.() -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        shape = RoundedCornerShape(
            topStart = DesignTokens.Radius.sheet,
            topEnd = DesignTokens.Radius.sheet,
        ),
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = DesignTokens.Elevation.none,
        scrimColor = DesignTokens.Semantic.dialogScrim,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        modifier = modifier
            .widthIn(max = DesignTokens.Touch.contentMaxWidth)
            .testTag(testTag),
    ) {
        FormModalSheetChrome(
            title = title,
            subtitle = subtitle,
            onDismissRequest = onDismissRequest,
            testTag = testTag,
            actions = actions,
        ) {
            DialogBodyScrollContainer(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(horizontal = DesignTokens.Spacing.lg),
                content = body,
            )
        }
    }
}

/**
 * Lazy-list variant of [FormModalSheet] so long lists never nest inside a Column verticalScroll.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormModalLazySheet(
    title: String,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    testTag: String = "form_modal_lazy_sheet",
    actions: (@Composable RowScope.() -> Unit)? = null,
    content: LazyListScope.() -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        shape = RoundedCornerShape(
            topStart = DesignTokens.Radius.sheet,
            topEnd = DesignTokens.Radius.sheet,
        ),
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = DesignTokens.Elevation.none,
        scrimColor = DesignTokens.Semantic.dialogScrim,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        modifier = modifier
            .widthIn(max = DesignTokens.Touch.contentMaxWidth)
            .testTag(testTag),
    ) {
        FormModalSheetChrome(
            title = title,
            subtitle = subtitle,
            onDismissRequest = onDismissRequest,
            testTag = testTag,
            actions = actions,
        ) {
            assertNotNestedDialogScroller(LocalInsideDialogBodyScroller.current)
            CompositionLocalProvider(LocalInsideDialogBodyScroller provides true) {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .padding(horizontal = DesignTokens.Spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                    content = content,
                )
            }
        }
    }
}

@Composable
internal fun FormModalSheetChrome(
    title: String,
    subtitle: String?,
    onDismissRequest: () -> Unit,
    testTag: String,
    actions: (@Composable RowScope.() -> Unit)?,
    bodySlot: @Composable ColumnScope.() -> Unit,
) {
    val bottomSafeInsets = rememberNavigationAndCutoutBottomInsets()
        .union(WindowInsets.ime)
        .only(WindowInsetsSides.Bottom)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(bottomSafeInsets),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = DesignTokens.Spacing.lg,
                    end = DesignTokens.Spacing.sm,
                    bottom = DesignTokens.Spacing.sm,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(
                onClick = onDismissRequest,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("${testTag}_close"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.close_label),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        bodySlot()

        if (actions != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = DesignTokens.Spacing.lg,
                        end = DesignTokens.Spacing.lg,
                        top = DesignTokens.Spacing.md,
                        bottom = DesignTokens.Spacing.md,
                    )
                    .testTag("${testTag}_action_row"),
                horizontalArrangement = Arrangement.spacedBy(
                    space = DesignTokens.Touch.buttonGap,
                    alignment = Alignment.End,
                ),
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
        } else {
            Spacer(modifier = Modifier.height(DesignTokens.Spacing.md))
        }
    }
}

/**
 * Reusable modal bottom sheet allowing parents to switch between linked children.
 */
@Composable
fun ChildSwitcherBottomSheet(
    children: List<ChildSummary>,
    selectedChildIndex: Int,
    isHindi: Boolean,
    onSelectChild: (Int) -> Unit,
    onDismiss: () -> Unit,
    onAddChild: (() -> Unit)? = null,
) {
    FormModalLazySheet(
        title = stringResource(R.string.select_child_label),
        onDismissRequest = onDismiss,
        testTag = "child_switcher_sheet",
        actions = if (onAddChild != null) {
            {
                SecondaryButton(
                    text = stringResource(R.string.add_child_button),
                    onClick = {
                        onAddChild()
                        onDismiss()
                    },
                    testTag = "child_switcher_add_button",
                )
            }
        } else {
            null
        },
    ) {
        itemsIndexed(children, key = { _, item -> item.child.id }) { index, summary ->
            val selected = index == selectedChildIndex
            val childName = summary.child.displayName(isHindi)
            val classRoll = ParentDisplayFormatters.formatClassAndRoll(
                className = summary.child.className,
                section = summary.child.section,
                rollNumber = summary.child.rollNumber,
                isHindi = isHindi,
            )
            val schoolName = ParentDisplayFormatters.formatSchoolName(
                child = summary.child,
                isHindi = isHindi,
                emptyFallback = stringResource(R.string.school_fallback_name),
            )
            val subtitle = listOf(classRoll, schoolName).filter { it.isNotBlank() }.joinToString(" • ")
            ListItemRow(
                title = childName,
                subtitle = subtitle,
                leading = {
                    AppAvatar(
                        name = childName,
                        photoUrl = summary.child.photoUrl,
                        contentDescription = childName,
                        size = 42.dp,
                    )
                },
                trailing = if (selected) {
                    {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = stringResource(R.string.ui_selected_label),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                } else {
                    null
                },
                onClick = {
                    onSelectChild(index)
                    onDismiss()
                },
                testTag = "child_switcher_item_${summary.child.id}",
            )
        }
    }
}
