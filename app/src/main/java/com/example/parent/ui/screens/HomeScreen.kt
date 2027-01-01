package com.example.parent.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.parent.R
import com.example.parent.data.DataErrorKind
import com.example.parent.data.LearningScheduleHelpers
import com.example.parent.data.ParentSuiteCloudSync
import com.example.parent.data.ParentSuiteLocalPrefs
import com.example.parent.data.ParentSyncedSuitePolicy
import com.example.parent.model.AttendanceStatus
import com.example.parent.model.ChildEnrollmentStatus
import com.example.parent.model.ChildSummary
import com.example.parent.ui.design.ChildSwitcherBottomSheet
import com.example.parent.ui.design.DesignDataErrorState
import com.example.parent.ui.design.DesignStatusChip
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.DesignUpdateRequiredCard
import com.example.parent.ui.design.EmptyState
import com.example.parent.ui.design.OfflineBanner
import com.example.parent.ui.design.SkeletonCard
import com.example.parent.ui.state.AddChildFlowUiState
import com.example.parent.ui.state.HomeBusRowState
import com.example.parent.ui.state.ScreenDataState
import com.example.parent.ui.theme.AppTopHeader
import com.example.parent.ui.theme.LocalReduceMotion
import com.example.parent.ui.theme.ParentDisplayFormatters
import com.example.parent.ui.theme.StaggeredGlassEntrance
import com.example.parent.ui.theme.StatusMessageBox
import com.example.parent.ui.theme.StatusTone
import com.example.parent.ui.theme.rememberScrollBottomPadding
import com.example.parent.ui.theme.systemBottomInsetPaddingIfNotConsumed
import com.example.parent.ui.theme.systemHorizontalCutoutPaddingIfNotConsumed
import kotlinx.coroutines.delay
import com.example.parent.model.i18n.parentUiStr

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
    isFromCache: Boolean = false,
    linkCodeInput: String? = null,
    onLinkCodeInputChange: ((String) -> Unit)? = null,
    onSubmitLinkCode: () -> Unit = {},
    isLinkingChild: Boolean = false,
    linkCodeError: String? = null,
    linkCooldownRemainingMinutes: Int = 0,
    onOpenDiary: () -> Unit = onOpenNotices,
    onOpenCurriculum: () -> Unit = {},
    onOpenLibrary: () -> Unit = {},
    unreadNoticesCount: Int = 0,
    nowMsProvider: () -> Long = System::currentTimeMillis,
    twoStepAddChildState: AddChildFlowUiState? = null,
    onTwoStepSchoolCodeChange: (String) -> Unit = {},
    onTwoStepFindSchool: () -> Unit = {},
    onTwoStepChangeSchool: () -> Unit = {},
    onTwoStepChildCodeChange: (String) -> Unit = {},
    onTwoStepSubmitChildCode: () -> Unit = {},
    onTwoStepAdvancedTokenChange: (String) -> Unit = {},
    onTwoStepSubmitAdvancedToken: () -> Unit = {},
    onTwoStepOpenAdvancedToken: () -> Unit = {},
    onTwoStepBackToSteps: () -> Unit = {},
    busRowUiState: HomeBusRowState? = null,
    onOpenBusTracking: () -> Unit = {},
    onOpenTimetable: () -> Unit = {},
    onOpenCalendar: () -> Unit = {},
    onOpenMessenger: () -> Unit = {},
    onOpenAiHelper: () -> Unit = {},
    onOpenAddChild: (() -> Unit)? = null,
    doneHomeworkIds: Set<String> = emptySet(),
    showFirstRunTips: Boolean = false,
    onDismissFirstRunTips: () -> Unit = {},
    isChildUnlinked: Boolean = false,
) {
    val reduceMotion = LocalReduceMotion.current
    val scrollBottomPadding = rememberScrollBottomPadding(extraGap = DesignTokens.Spacing.md)
    var fallbackCodeInput by rememberSaveable { mutableStateOf("") }
    var showChildSwitcher by rememberSaveable { mutableStateOf(false) }
    var wasRefreshing by remember { mutableStateOf(false) }
    var showJustUpdated by remember { mutableStateOf(false) }

    LaunchedEffect(isRefreshing, isOnline) {
        if (isRefreshing) {
            wasRefreshing = true
            showJustUpdated = false
        } else if (wasRefreshing) {
            wasRefreshing = false
            if (isOnline) {
                showJustUpdated = true
            }
        }
    }
    LaunchedEffect(showJustUpdated) {
        if (showJustUpdated) {
            delay(JUST_UPDATED_DURATION_MS)
            showJustUpdated = false
        }
    }

    val resolvedCodeInput = linkCodeInput ?: fallbackCodeInput
    val resolvedCodeChange: (String) -> Unit = onLinkCodeInputChange ?: { fallbackCodeInput = it }
    val loadedList = (childrenState as? ScreenDataState.Content)?.data ?: children
    val activeHeaderChild = loadedList.getOrNull(
        selectedChildIndex.coerceIn(0, (loadedList.size - 1).coerceAtLeast(0)),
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
                start = DesignTokens.Spacing.screenMargin,
                end = DesignTokens.Spacing.screenMargin,
                top = DesignTokens.Spacing.sm,
                bottom = scrollBottomPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm),
        ) {
            item(key = "home_header") {
                val childClassText = activeHeaderChild?.let { summary ->
                    val classLabel = listOf(summary.child.className.trim(), summary.child.section.trim())
                        .filter { it.isNotEmpty() }
                        .joinToString("-")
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
                    androidx.compose.foundation.layout.Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    ) {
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
                            modifier = Modifier.weight(1f),
                        )
                        androidx.compose.material3.IconButton(
                            onClick = onOpenAiHelper,
                            modifier = Modifier.testTag("parent_home_ai_helper_btn"),
                        ) {
                            androidx.compose.material3.Icon(
                                imageVector = androidx.compose.material.icons.Icons.Rounded.AutoAwesome,
                                contentDescription = parentUiStr(isHindi, "AI सहायक", "AI Helper"),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        androidx.compose.material3.IconButton(
                            onClick = onOpenMessenger,
                            modifier = Modifier.testTag("parent_home_messenger_btn"),
                        ) {
                            androidx.compose.material3.Icon(
                                imageVector = androidx.compose.material.icons.Icons.Rounded.Forum,
                                contentDescription = parentUiStr(isHindi, "कैंपस मैसेंजर", "Campus Messenger"),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    AnimatedVisibility(visible = showJustUpdated) {
                        Text(
                            text = stringResource(R.string.ui_just_updated),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("home_just_updated_caption"),
                        )
                    }
                    if (isDemoSession) {
                        Text(
                            text = stringResource(R.string.demo_mode_banner),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if ((!isOnline || isFromCache) && children.isNotEmpty()) {
                        OfflineBanner(isOffline = !isOnline, onRetry = onRefresh)
                    }
                }
            }

            if (showFirstRunTips && childrenState is ScreenDataState.Content && !requiresAppUpdate) {
                item(key = "first_run_tips") {
                    HomeFirstRunTipsCard(onDismiss = onDismissFirstRunTips)
                }
            }

            item(key = "home_content") {
                if (requiresAppUpdate) {
                    DesignUpdateRequiredCard()
                    return@item
                }

                AnimatedContent(
                    targetState = childrenState,
                    transitionSpec = {
                        if (reduceMotion) fadeIn(snap()) togetherWith fadeOut(snap())
                        else fadeIn() togetherWith fadeOut()
                    },
                    label = "home_state_transition",
                ) { state ->
                    when (state) {
                        ScreenDataState.Loading -> Column(
                            modifier = Modifier.testTag("home_loading_skeleton"),
                            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm),
                        ) {
                            repeat(4) { SkeletonCard() }
                        }

                        ScreenDataState.Empty -> if (isChildUnlinked) {
                            EmptyState(
                                icon = Icons.Rounded.LinkOff,
                                title = stringResource(R.string.child_unlinked_title),
                                subtitle = stringResource(R.string.child_unlinked_subtitle),
                                actionLabel = stringResource(R.string.child_unlinked_relink_button),
                                onActionClick = onOpenAddChild ?: onRetry,
                                actionTestTag = "child_unlinked_relink_button",
                                testTag = "child_unlinked_state",
                            )
                        } else {
                            HomeEmptyStateContent(
                                isUsingFirestore = isUsingFirestore,
                                isDemoSession = isDemoSession,
                                twoStepAddChildState = twoStepAddChildState,
                                onTwoStepSchoolCodeChange = onTwoStepSchoolCodeChange,
                                onTwoStepFindSchool = onTwoStepFindSchool,
                                onTwoStepChangeSchool = onTwoStepChangeSchool,
                                onTwoStepChildCodeChange = onTwoStepChildCodeChange,
                                onTwoStepSubmitChildCode = onTwoStepSubmitChildCode,
                                onTwoStepAdvancedTokenChange = onTwoStepAdvancedTokenChange,
                                onTwoStepSubmitAdvancedToken = onTwoStepSubmitAdvancedToken,
                                onTwoStepOpenAdvancedToken = onTwoStepOpenAdvancedToken,
                                onTwoStepBackToSteps = onTwoStepBackToSteps,
                                resolvedCodeInput = resolvedCodeInput,
                                resolvedCodeChange = resolvedCodeChange,
                                onSubmitLinkCode = onSubmitLinkCode,
                                isLinkingChild = isLinkingChild,
                                linkCodeError = linkCodeError,
                                linkCooldownRemainingMinutes = linkCooldownRemainingMinutes,
                                onOpenAddChild = onOpenAddChild,
                            )
                        }

                        ScreenDataState.Error -> if (isChildUnlinked && dataErrorKind == DataErrorKind.PERMISSION_DENIED) {
                            EmptyState(
                                icon = Icons.Rounded.LinkOff,
                                title = stringResource(R.string.child_unlinked_title),
                                subtitle = stringResource(R.string.child_unlinked_subtitle),
                                actionLabel = stringResource(R.string.child_unlinked_relink_button),
                                onActionClick = onOpenAddChild ?: onRetry,
                                actionTestTag = "child_unlinked_relink_button",
                                testTag = "child_unlinked_state",
                            )
                        } else {
                            DesignDataErrorState(
                                onRetry = onRetry,
                                cardTestTag = "home_error_state",
                                retryTestTag = "home_retry_button",
                                errorKind = dataErrorKind,
                                onRelink = onOpenAddChild,
                            )
                        }

                        is ScreenDataState.Content -> {
                            val loadedChildren = state.data
                            val activeSummary = loadedChildren.getOrNull(
                                selectedChildIndex.coerceIn(0, (loadedChildren.size - 1).coerceAtLeast(0)),
                            )
                            HomeLoadedBody(
                                loadedChildren = loadedChildren,
                                selectedChildIndex = selectedChildIndex,
                                activeSummary = activeSummary,
                                isHindi = isHindi,
                                isOffline = !isOnline,
                                isDemoSession = isDemoSession,
                                unreadNoticesCount = unreadNoticesCount,
                                doneHomeworkIds = doneHomeworkIds,
                                nowMs = nowMsProvider(),
                                busRowUiState = busRowUiState,
                                canOpenSwitcher = loadedChildren.size > 1 || onOpenAddChild != null,
                                onOpenSwitcher = { showChildSwitcher = true },
                                onSelectChild = onSelectChild,
                                onOpenAttendance = onOpenAttendance,
                                onOpenFees = onOpenFees,
                                onOpenNotices = onOpenNotices,
                                onOpenResults = onOpenResults,
                                onOpenDiary = onOpenDiary,
                                onOpenCurriculum = onOpenCurriculum,
                                onOpenLibrary = onOpenLibrary,
                                onOpenTimetable = onOpenTimetable,
                                onOpenCalendar = onOpenCalendar,
                                onOpenBusTracking = onOpenBusTracking,
                                onOpenMessenger = onOpenMessenger,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showChildSwitcher && loadedList.isNotEmpty()) {
        ChildSwitcherBottomSheet(
            children = loadedList,
            selectedChildIndex = selectedChildIndex,
            isHindi = isHindi,
            onSelectChild = onSelectChild,
            onDismiss = { showChildSwitcher = false },
            onAddChild = onOpenAddChild,
        )
    }
}

