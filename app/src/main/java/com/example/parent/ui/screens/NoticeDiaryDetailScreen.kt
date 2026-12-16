package com.example.parent.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.parent.R
import com.example.parent.data.LearningScheduleHelpers
import com.example.parent.model.DiaryEntry
import com.example.parent.model.NoticeItem
import com.example.parent.ui.theme.AppTopHeader
import com.example.parent.ui.theme.LiquidGlassCard
import com.example.parent.ui.theme.ParentDisplayFormatters
import com.example.parent.ui.theme.StatusChip
import com.example.parent.ui.theme.StatusTone
import com.example.parent.ui.theme.rememberScrollBottomPadding
import com.example.parent.ui.theme.systemBottomInsetPaddingIfNotConsumed
import com.example.parent.ui.theme.systemHorizontalCutoutPaddingIfNotConsumed

sealed interface DetailPayload {
    data class Notice(val item: NoticeItem) : DetailPayload
    data class Diary(val item: DiaryEntry) : DetailPayload
}

@Composable
fun NoticeDiaryDetailScreen(
    payload: DetailPayload,
    isHindi: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    isDemoSession: Boolean = true,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val bottomPadding = rememberScrollBottomPadding()
    val shareChooserTitle = stringResource(R.string.detail_share_chooser)

    Column(
        modifier = modifier
            .fillMaxSize()
            .systemHorizontalCutoutPaddingIfNotConsumed()
            .systemBottomInsetPaddingIfNotConsumed()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        AppTopHeader(
            title = stringResource(R.string.detail_title),
            titleStyle = MaterialTheme.typography.titleLarge,
            onBackClick = onBack,
            backButtonTestTag = "detail_back_button",
            showDemoBadge = isDemoSession,
            applySystemTopInsets = true,
            headerTestTag = "detail_header",
            horizontalPadding = 0.dp,
            topSpacingAfterInset = 0.dp,
            bottomSpacing = 0.dp,
        )

        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("detail_content_card"),
            elevated = true,
            cornerRadius = 26.dp,
        ) {
            when (payload) {
                is DetailPayload.Notice -> {
                    val item = payload.item
                    val categoryText = (if (isHindi) item.categoryHi else item.categoryEn).trim()
                    if (categoryText.isNotBlank()) {
                        StatusChip(
                            text = categoryText,
                            tone = if (item.isImportant) StatusTone.DANGER else StatusTone.INFO,
                            cornerRadius = 10.dp,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                    Text(
                        text = if (isHindi) item.titleHi else item.titleEn,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    val formattedDate = ParentDisplayFormatters.formatDate(
                        raw = item.dateLabel,
                        isHindi = isHindi,
                    ).takeIf { it.isNotBlank() && it != "—" }
                    if (formattedDate != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.posted_on_format, formattedDate),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    val noticeBody = (if (isHindi) item.bodyHi else item.bodyEn).trim()
                    if (noticeBody.isNotBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = noticeBody,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                is DetailPayload.Diary -> {
                    val item = payload.item
                    val subjectText = (if (isHindi) item.subjectHi else item.subjectEn).trim()
                    if (subjectText.isNotBlank()) {
                        StatusChip(
                            text = subjectText,
                            tone = StatusTone.INFO,
                            cornerRadius = 10.dp,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                    Text(
                        text = if (isHindi) item.titleHi else item.titleEn,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    val formattedAssigned = ParentDisplayFormatters.formatDate(
                        raw = item.assignedDate,
                        isHindi = isHindi,
                    ).takeIf { it.isNotBlank() && it != "—" }
                    val formattedDue = ParentDisplayFormatters.formatDate(
                        raw = item.dueDate,
                        isHindi = isHindi,
                    ).takeIf { it.isNotBlank() && it != "—" }
                    val metaLine = listOfNotNull(
                        formattedAssigned?.let { stringResource(R.string.posted_on_format, it) },
                        formattedDue?.let { stringResource(R.string.diary_due_date_format, it) },
                    ).joinToString(" • ")
                    if (metaLine.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = metaLine,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (formattedDue != null) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    val descriptionText = (if (isHindi) item.descriptionHi else item.descriptionEn).trim()
                    if (descriptionText.isNotBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(12.dp))
                        val segments = ParentDisplayFormatters.parseDiaryLines(descriptionText)
                        if (segments.any { it.prefix != null }) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                segments.forEach { seg ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        if (seg.prefix != null) {
                                            Text(
                                                text = seg.prefix,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        Text(
                                            text = seg.text,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        } else {
                            Text(
                                text = descriptionText,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            val shareText = when (payload) {
                is DetailPayload.Diary -> LearningScheduleHelpers.buildShareDiaryText(payload.item, isHindi = isHindi)
                is DetailPayload.Notice -> {
                    val item = payload.item
                    val title = if (isHindi) item.titleHi else item.titleEn
                    val body = if (isHindi) item.bodyHi else item.bodyEn
                    val date = ParentDisplayFormatters.formatDate(item.dateLabel, isHindi = isHindi)
                        .takeIf { it.isNotBlank() && it != "—" }
                    listOfNotNull(title, date, body.takeIf { it.isNotBlank() }).joinToString("\n\n")
                }
            }
            FilledTonalButton(
                onClick = {
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, shareText)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(sendIntent, shareChooserTitle))
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("detail_share_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.detail_share_button))
            }
        }
    }
}
