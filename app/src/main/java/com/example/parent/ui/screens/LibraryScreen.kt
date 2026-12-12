package com.example.parent.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.parent.R
import com.example.parent.data.DataErrorKind
import com.example.parent.data.DiaryDueClassifier
import com.example.parent.data.LibraryLoanDueKind
import com.example.parent.model.ChildEnrollmentStatus
import com.example.parent.model.LibraryLoanItem
import com.example.parent.model.LibrarySummary
import com.example.parent.ui.state.ScreenDataState
import com.example.parent.ui.theme.AppTopHeader
import com.example.parent.ui.theme.GlassAppUpdateRequiredCard
import com.example.parent.ui.theme.GlassEmptyStateCard
import com.example.parent.ui.theme.GlassErrorStateCard
import com.example.parent.ui.theme.GlassLoadingStateList
import com.example.parent.ui.theme.LiquidGlassCard
import com.example.parent.ui.theme.LocalReduceMotion
import com.example.parent.ui.theme.ParentDisplayFormatters
import com.example.parent.ui.theme.StaggeredGlassEntrance
import com.example.parent.ui.theme.StatusChip
import com.example.parent.ui.theme.StatusMessageBox
import com.example.parent.ui.theme.StatusTone
import com.example.parent.ui.theme.rememberScrollBottomPadding
import com.example.parent.ui.theme.systemBottomInsetPaddingIfNotConsumed
import com.example.parent.ui.theme.systemHorizontalCutoutPaddingIfNotConsumed

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(
    library: LibrarySummary?,
    isHindi: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    libraryState: ScreenDataState<LibrarySummary> = when {
        library == null || !library.hasDisplayableSummary -> ScreenDataState.Empty
        else -> ScreenDataState.Content(library)
    },
    childStatus: ChildEnrollmentStatus = ChildEnrollmentStatus.ACTIVE,
    readOnlyUntilMs: Long? = null,
    leftDateLabel: String = "",
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onRetry: () -> Unit = {},
    isDemoSession: Boolean = true,
    requiresAppUpdate: Boolean = false,
    dataErrorKind: DataErrorKind = DataErrorKind.GENERIC,
    nowMsProvider: () -> Long = System::currentTimeMillis,
) {
    BackHandler(onBack = onBack)
    val reduceMotion = LocalReduceMotion.current
    val scrollBottomPadding = rememberScrollBottomPadding()
    val nowMs = nowMsProvider()

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier
            .fillMaxSize()
            .systemHorizontalCutoutPaddingIfNotConsumed()
            .systemBottomInsetPaddingIfNotConsumed()
            .testTag("library_pull_refresh"),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("library_list"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = scrollBottomPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                AppTopHeader(
                    title = stringResource(R.string.library_screen_title),
                    titleStyle = MaterialTheme.typography.titleLarge,
                    onBackClick = onBack,
                    backButtonTestTag = "library_back_button",
                    showDemoBadge = isDemoSession,
                    applySystemTopInsets = true,
                    headerTestTag = "library_header",
                    horizontalPadding = 0.dp,
                    topSpacingAfterInset = 0.dp,
                    bottomSpacing = 0.dp,
                )
            }

            if (childStatus == ChildEnrollmentStatus.LEFT) {
                item {
                    LeftChildBannerNotice(
                        readOnlyUntilMs = readOnlyUntilMs,
                        leftDateLabel = leftDateLabel,
                        isHindi = isHindi,
                        testTag = "library_left_banner",
                    )
                }
            }

            item {
                if (requiresAppUpdate) {
                    GlassAppUpdateRequiredCard()
                    return@item
                }
                AnimatedContent(
                    targetState = libraryState,
                    transitionSpec = {
                        if (reduceMotion) {
                            fadeIn(snap()) togetherWith fadeOut(snap())
                        } else {
                            fadeIn() togetherWith fadeOut()
                        }
                    },
                    label = "library_state_transition",
                ) { state ->
                    when (state) {
                        ScreenDataState.Loading -> GlassLoadingStateList(
                            testTag = "library_loading_skeleton",
                            cardCount = 3,
                        )

                        ScreenDataState.Empty -> GlassEmptyStateCard(
                            icon = Icons.Rounded.LocalLibrary,
                            title = stringResource(R.string.library_empty_title),
                            subtitle = stringResource(R.string.library_empty_subtitle),
                            testTag = "library_empty_state",
                        )

                        ScreenDataState.Error -> GlassErrorStateCard(
                            onRetry = onRetry,
                            cardTestTag = "library_error_state",
                            retryTestTag = "library_retry_button",
                            errorKind = dataErrorKind,
                        )

                        is ScreenDataState.Content -> {
                            val data = state.data
                            if (!data.hasDisplayableSummary) {
                                GlassEmptyStateCard(
                                    icon = Icons.Rounded.LocalLibrary,
                                    title = stringResource(R.string.library_empty_title),
                                    subtitle = stringResource(R.string.library_empty_subtitle),
                                    testTag = "library_empty_state",
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    if (data.pendingFinePaise > 0L) {
                                        val formattedFine = ParentDisplayFormatters.formatRupeesFromPaise(
                                            paise = data.pendingFinePaise,
                                        )
                                        StatusMessageBox(
                                            tone = StatusTone.WARNING,
                                            title = stringResource(
                                                R.string.library_fine_title_format,
                                                formattedFine,
                                            ),
                                            message = stringResource(R.string.library_fine_counter_note),
                                            icon = Icons.Rounded.Info,
                                            iconContentDescription = stringResource(
                                                R.string.library_fine_title_format,
                                                formattedFine,
                                            ),
                                            cornerRadius = 20.dp,
                                            testTag = "library_pending_fine_card",
                                        )
                                    }

                                    if (data.openCount > 0 || data.overdueCount > 0) {
                                        FlowRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            if (data.openCount > 0) {
                                                StatusChip(
                                                    text = stringResource(
                                                        R.string.library_open_count_chip,
                                                        data.openCount,
                                                    ),
                                                    tone = StatusTone.INFO,
                                                    icon = Icons.Rounded.LocalLibrary,
                                                    modifier = Modifier.testTag("library_open_count_chip"),
                                                )
                                            }
                                            if (data.overdueCount > 0) {
                                                StatusChip(
                                                    text = stringResource(
                                                        R.string.library_overdue_count_chip,
                                                        data.overdueCount,
                                                    ),
                                                    tone = StatusTone.DANGER,
                                                    icon = Icons.Rounded.WarningAmber,
                                                    modifier = Modifier.testTag("library_overdue_count_chip"),
                                                )
                                            }
                                        }
                                    }

                                    if (data.openLoans.isEmpty()) {
                                        StatusMessageBox(
                                            tone = StatusTone.INFO,
                                            message = stringResource(R.string.library_loans_unavailable_note),
                                            icon = Icons.Rounded.Info,
                                            cornerRadius = 18.dp,
                                            testTag = "library_loans_unavailable_note",
                                        )
                                    } else {
                                        data.openLoans.forEachIndexed { idx, loan ->
                                            StaggeredGlassEntrance(index = idx) {
                                                LibraryLoanCard(
                                                    loan = loan,
                                                    index = idx,
                                                    isHindi = isHindi,
                                                    nowMs = nowMs,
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
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LibraryLoanCard(
    loan: LibraryLoanItem,
    index: Int,
    isHindi: Boolean,
    nowMs: Long,
) {
    val dueClassification = DiaryDueClassifier.classifyLibraryLoanDue(
        rawDueDate = loan.dueDate,
        fallbackOverdueFlag = loan.overdue,
        nowMs = nowMs,
    )
    val formattedDueDate = ParentDisplayFormatters.formatDate(
        raw = loan.dueDate,
        isHindi = isHindi,
    ).takeIf { it.isNotBlank() && it != "—" }

    val badgeSpec = when (dueClassification.kind) {
        LibraryLoanDueKind.OVERDUE_DAYS -> Triple(
            if (dueClassification.dayCount == 1) {
                stringResource(R.string.library_badge_overdue_one)
            } else {
                stringResource(R.string.library_badge_overdue_many, dueClassification.dayCount)
            },
            StatusTone.DANGER,
            Icons.Rounded.WarningAmber,
        )
        LibraryLoanDueKind.OVERDUE_NO_DATE -> Triple(
            stringResource(R.string.library_badge_overdue_generic),
            StatusTone.DANGER,
            Icons.Rounded.WarningAmber,
        )
        LibraryLoanDueKind.DUE_TODAY -> Triple(
            stringResource(R.string.library_badge_due_today),
            StatusTone.WARNING,
            Icons.Rounded.Schedule,
        )
        LibraryLoanDueKind.DUE_TOMORROW -> Triple(
            stringResource(R.string.library_badge_due_tomorrow),
            StatusTone.INFO,
            Icons.Rounded.Schedule,
        )
        LibraryLoanDueKind.DUE_IN_DAYS -> Triple(
            stringResource(R.string.library_badge_due_in_days, dueClassification.dayCount),
            StatusTone.SUCCESS,
            Icons.Rounded.EventAvailable,
        )
        LibraryLoanDueKind.NO_DUE_DATE -> null
    }

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("library_loan_card_$index"),
        cornerRadius = 22.dp,
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = loan.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .semantics { heading() },
            )
            if (badgeSpec != null) {
                StatusChip(
                    text = badgeSpec.first,
                    tone = badgeSpec.second,
                    icon = badgeSpec.third,
                    cornerRadius = 10.dp,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    textStyle = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.testTag("library_loan_badge_$index"),
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (formattedDueDate != null) {
                stringResource(R.string.library_due_date_format, formattedDueDate)
            } else {
                stringResource(R.string.library_due_date_missing)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
