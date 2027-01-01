package com.example.parent.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.saveable.rememberSaveable
import com.example.parent.R
import com.example.parent.data.DataErrorKind
import com.example.parent.model.ChildSummary
import com.example.parent.model.DiaryEntry
import com.example.parent.model.NoticeItem
import com.example.parent.model.ParentFeedbackCategory
import com.example.parent.ui.design.DesignDataErrorState
import com.example.parent.ui.design.DesignLoadingSkeletonList
import com.example.parent.ui.design.DesignSegmentButton
import com.example.parent.ui.design.DesignStatusChip
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.DesignUpdateRequiredCard
import com.example.parent.ui.design.EmptyState
import com.example.parent.ui.design.FormField
import com.example.parent.ui.design.InfoCard
import com.example.parent.ui.design.OfflineBanner
import com.example.parent.ui.design.ScreenScaffold
import com.example.parent.ui.design.SecondaryButton
import com.example.parent.ui.state.ScreenDataState
import com.example.parent.ui.theme.AppTopHeader
import com.example.parent.ui.theme.DemoBadge
import com.example.parent.ui.theme.ParentDisplayFormatters
import com.example.parent.ui.theme.StatusTone
import com.example.parent.model.i18n.parentUiStr

@Composable
internal fun DiaryFilterChip(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    val allowTwoLines = LocalDensity.current.fontScale >= 1.5f
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        shape = RoundedCornerShape(DesignTokens.Radius.button),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NoticeListCard(
    notice: NoticeItem,
    isUnread: Boolean,
    isHindi: Boolean,
    isDemoSession: Boolean,
    onClick: () -> Unit,
) {
    InfoCard(
        elevated = false,
        onClick = onClick,
        testTag = "notice_card_${notice.id}",
    ) {
        val rawCategory = (parentUiStr(isHindi, notice.categoryHi, notice.categoryEn)).trim()
        val noticeCategoryLabel = when {
            notice.isImportant -> stringResource(R.string.priority_important)
            rawCategory.isNotBlank() -> rawCategory
            else -> notice.kind.trim()
        }
        val formattedNoticeDate = ParentDisplayFormatters.formatDate(
            raw = notice.dateLabel,
            isHindi = isHindi,
        ).takeIf { it.isNotBlank() && it != "—" }

        if (notice.pinned || isUnread || noticeCategoryLabel.isNotBlank() || formattedNoticeDate != null) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
                    verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
                ) {
                    if (isUnread) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .align(Alignment.CenterVertically)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                        )
                        DesignStatusChip(
                            text = stringResource(R.string.notice_unread_badge),
                            tone = StatusTone.INFO,
                            testTag = "notice_unread_dot_${notice.id}",
                        )
                    }
                    if (notice.pinned) {
                        DesignStatusChip(
                            text = stringResource(R.string.notice_pinned_badge),
                            tone = StatusTone.WARNING,
                            icon = Icons.Rounded.PushPin,
                            testTag = "notice_pinned_badge_${notice.id}",
                        )
                    }
                    val noticeContext = androidx.compose.ui.platform.LocalContext.current
                    if (com.example.parent.data.ParentSuiteLocalPrefs.isCircularAcknowledged(noticeContext, notice.id)) {
                        DesignStatusChip(
                            text = stringResource(R.string.circular_acknowledged_badge),
                            tone = StatusTone.SUCCESS,
                            testTag = "notice_acknowledged_badge_${notice.id}",
                        )
                    }
                    if (noticeCategoryLabel.isNotBlank()) {
                        DesignStatusChip(
                            text = noticeCategoryLabel,
                            tone = if (notice.isImportant) StatusTone.DANGER else StatusTone.INFO,
                        )
                    }
                }
                if (formattedNoticeDate != null) {
                    Text(
                        text = formattedNoticeDate,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterVertically),
                    )
                }
            }
            Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
        }
        Text(
            text = parentUiStr(isHindi, notice.titleHi, notice.titleEn),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        val noticeBody = (parentUiStr(isHindi, notice.bodyHi, notice.bodyEn)).trim()
        if (noticeBody.isNotBlank()) {
            Spacer(modifier = Modifier.height(DesignTokens.Spacing.xxs))
            Text(
                text = noticeBody,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
        ) {
            if (isDemoSession) {
                DemoBadge()
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.tap_to_view),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DiaryListCard(
    entry: DiaryEntry,
    isHindi: Boolean,
    isDemoSession: Boolean,
    onClick: () -> Unit,
) {
    InfoCard(
        elevated = false,
        onClick = onClick,
        testTag = "diary_card_${entry.id}",
    ) {
        val diarySubject = (parentUiStr(isHindi, entry.subjectHi, entry.subjectEn)).trim()
        val formattedDiaryDue = ParentDisplayFormatters.formatDate(
            raw = entry.dueDate,
            isHindi = isHindi,
        ).takeIf { it.isNotBlank() && it != "—" }
        val formattedAssigned = ParentDisplayFormatters.formatDate(
            raw = entry.assignedDate,
            isHindi = isHindi,
        ).takeIf { it.isNotBlank() && it != "—" }

        if (diarySubject.isNotBlank() || entry.hasAttachment || formattedDiaryDue != null || formattedAssigned != null) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
                    verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
                ) {
                    if (diarySubject.isNotBlank()) {
                        DesignStatusChip(
                            text = diarySubject,
                            tone = StatusTone.INFO,
                        )
                    }
                    if (entry.hasAttachment) {
                        DesignStatusChip(
                            text = stringResource(R.string.diary_attachment_badge),
                            tone = StatusTone.NEUTRAL,
                            icon = Icons.Rounded.AttachFile,
                            testTag = "diary_attachment_badge_${entry.id}",
                        )
                    }
                }
                if (formattedDiaryDue != null) {
                    Text(
                        text = stringResource(R.string.diary_due_date_format, formattedDiaryDue),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.align(Alignment.CenterVertically),
                    )
                } else if (formattedAssigned != null) {
                    Text(
                        text = stringResource(R.string.diary_assigned_date_format, formattedAssigned),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.align(Alignment.CenterVertically),
                    )
                }
            }
            Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
        }
        Text(
            text = parentUiStr(isHindi, entry.titleHi, entry.titleEn),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        val diaryDescription = (parentUiStr(isHindi, entry.descriptionHi, entry.descriptionEn)).trim()
        if (diaryDescription.isNotBlank()) {
            Spacer(modifier = Modifier.height(DesignTokens.Spacing.xxs))
            val segments = ParentDisplayFormatters.parseDiaryLines(diaryDescription)
            if (segments.any { it.prefix != null }) {
                Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs)) {
                    segments.take(3).forEach { seg ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
                        ) {
                            if (seg.prefix != null) {
                                Text(
                                    text = seg.prefix,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Text(
                                text = seg.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = diaryDescription,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
        ) {
            if (isDemoSession) {
                DemoBadge()
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.tap_to_view),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}
