package com.example.parent.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import com.example.parent.ui.design.DesignDataErrorState
import com.example.parent.ui.design.DesignLoadingSkeletonList
import com.example.parent.ui.design.DesignStatusChip
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.DesignUpdateRequiredCard
import com.example.parent.ui.design.EmptyState
import com.example.parent.ui.design.InfoCard
import com.example.parent.ui.design.OfflineBanner
import com.example.parent.ui.design.ScreenScaffold
import com.example.parent.ui.state.ScreenDataState
import com.example.parent.ui.theme.AppTopHeader
import com.example.parent.ui.theme.ParentDisplayFormatters
import com.example.parent.ui.theme.StatusMessageBox
import com.example.parent.ui.theme.StatusTone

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
    isOffline: Boolean = false,
) {
    BackHandler(onBack = onBack)
    val nowMs = nowMsProvider()

    ScreenScaffold(modifier = modifier) { scrollBottomPadding ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .testTag("library_pull_refresh"),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("library_list"),
                contentPadding = PaddingValues(
                    start = DesignTokens.Spacing.screenMargin,
                    end = DesignTokens.Spacing.screenMargin,
                    top = DesignTokens.Spacing.sm,
                    bottom = scrollBottomPadding,
                ),
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm),
            ) {
                item(key = "header") {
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

                if (isOffline) {
                    item(key = "offline_banner") { OfflineBanner(onRetry = onRefresh) }
                }

                if (childStatus == ChildEnrollmentStatus.LEFT) {
                    item(key = "left_banner") {
                        LeftChildBannerNotice(
                            readOnlyUntilMs = readOnlyUntilMs,
                            leftDateLabel = leftDateLabel,
                            isHindi = isHindi,
                            testTag = "library_left_banner",
                        )
                    }
                }

                if (requiresAppUpdate) {
                    item(key = "app_update") { DesignUpdateRequiredCard() }
                    return@LazyColumn
                }

                when (libraryState) {
                    ScreenDataState.Loading -> item(key = "loading") {
                        DesignLoadingSkeletonList(
                            testTag = "library_loading_skeleton",
                            cardCount = 3,
                        )
                    }

                    ScreenDataState.Empty -> item(key = "empty") {
                        EmptyState(
                            icon = Icons.Rounded.LocalLibrary,
                            title = stringResource(R.string.library_empty_title),
                            subtitle = stringResource(R.string.library_empty_subtitle),
                            testTag = "library_empty_state",
                        )
                    }

                    ScreenDataState.Error -> item(key = "error") {
                        DesignDataErrorState(
                            onRetry = onRetry,
                            cardTestTag = "library_error_state",
                            retryTestTag = "library_retry_button",
                            errorKind = dataErrorKind,
                        )
                    }

                    is ScreenDataState.Content -> {
                        val data = libraryState.data
                        if (!data.hasDisplayableSummary) {
                            item(key = "empty_summary") {
                                EmptyState(
                                    icon = Icons.Rounded.LocalLibrary,
                                    title = stringResource(R.string.library_empty_title),
                                    subtitle = stringResource(R.string.library_empty_subtitle),
                                    testTag = "library_empty_state",
                                )
                            }
                            return@LazyColumn
                        }

                        if (data.pendingFinePaise > 0L) {
                            item(key = "pending_fine") {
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
                                    cornerRadius = DesignTokens.Radius.card,
                                    testTag = "library_pending_fine_card",
                                )
                            }
                        }

                        if (data.openCount > 0 || data.overdueCount > 0) {
                            item(key = "summary_chips") {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                                    verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
                                ) {
                                    if (data.openCount > 0) {
                                        DesignStatusChip(
                                            text = stringResource(
                                                R.string.library_open_count_chip,
                                                data.openCount,
                                            ),
                                            tone = StatusTone.INFO,
                                            icon = Icons.Rounded.LocalLibrary,
                                            testTag = "library_open_count_chip",
                                        )
                                    }
                                    if (data.overdueCount > 0) {
                                        DesignStatusChip(
                                            text = stringResource(
                                                R.string.library_overdue_count_chip,
                                                data.overdueCount,
                                            ),
                                            tone = StatusTone.DANGER,
                                            icon = Icons.Rounded.WarningAmber,
                                            testTag = "library_overdue_count_chip",
                                        )
                                    }
                                }
                            }
                        }

                        if (data.openLoans.isEmpty()) {
                            item(key = "loans_unavailable") {
                                StatusMessageBox(
                                    tone = StatusTone.INFO,
                                    message = stringResource(R.string.library_loans_unavailable_note),
                                    icon = Icons.Rounded.Info,
                                    cornerRadius = DesignTokens.Radius.card,
                                    testTag = "library_loans_unavailable_note",
                                )
                            }
                        } else {
                            itemsIndexed(
                                items = data.openLoans,
                                key = { idx, loan -> "loan_${loan.title}_$idx" },
                            ) { idx, loan ->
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

    InfoCard(
        elevated = false,
        testTag = "library_loan_card_$index",
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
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
                DesignStatusChip(
                    text = badgeSpec.first,
                    tone = badgeSpec.second,
                    icon = badgeSpec.third,
                    testTag = "library_loan_badge_$index",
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
