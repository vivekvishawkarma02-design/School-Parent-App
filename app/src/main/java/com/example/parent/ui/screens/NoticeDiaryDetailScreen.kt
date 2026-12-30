package com.example.parent.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.parent.R
import com.example.parent.data.LearningScheduleHelpers
import com.example.parent.data.ParentSuiteLocalPrefs
import com.example.parent.model.DiaryEntry
import com.example.parent.model.NoticeItem
import com.example.parent.ui.design.DesignStatusChip
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.InfoCard
import com.example.parent.ui.design.PrimaryButton
import com.example.parent.ui.design.ScreenScaffold
import com.example.parent.ui.design.SecondaryButton
import com.example.parent.ui.theme.AppTopHeader
import com.example.parent.ui.theme.ParentDisplayFormatters
import com.example.parent.ui.theme.StatusMessageBox
import com.example.parent.ui.theme.StatusTone
import com.example.parent.util.ParentReportPdfGenerator
import com.example.parent.util.ParentSchedulePdfExports
import com.example.parent.model.i18n.parentUiStr

sealed interface DetailPayload {
    data class Notice(val item: NoticeItem) : DetailPayload
    data class Diary(val item: DiaryEntry) : DetailPayload
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoticeDiaryDetailScreen(
    payload: DetailPayload,
    isHindi: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    isDemoSession: Boolean = true,
    childName: String = "",
    schoolName: String = "",
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val shareChooserTitle = stringResource(R.string.detail_share_chooser)

    ScreenScaffold(modifier = modifier) { bottomPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = DesignTokens.Spacing.screenMargin,
                    end = DesignTokens.Spacing.screenMargin,
                    top = DesignTokens.Spacing.sm,
                    bottom = bottomPadding,
                ),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm),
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

            InfoCard(
                elevated = false,
                testTag = "detail_content_card",
            ) {
                when (payload) {
                    is DetailPayload.Notice -> {
                        val item = payload.item
                        val categoryText = (parentUiStr(isHindi, item.categoryHi, item.categoryEn)).trim()
                        if (categoryText.isNotBlank()) {
                            DesignStatusChip(
                                text = categoryText,
                                tone = if (item.isImportant) StatusTone.DANGER else StatusTone.INFO,
                            )
                            Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))
                        }
                        Text(
                            text = parentUiStr(isHindi, item.titleHi, item.titleEn),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        val formattedDate = ParentDisplayFormatters.formatDate(
                            raw = item.dateLabel,
                            isHindi = isHindi,
                        ).takeIf { it.isNotBlank() && it != "—" }
                        if (formattedDate != null) {
                            Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
                            Text(
                                text = stringResource(R.string.posted_on_format, formattedDate),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        val noticeBody = (parentUiStr(isHindi, item.bodyHi, item.bodyEn)).trim()
                        if (noticeBody.isNotBlank()) {
                            Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))
                            HorizontalDivider()
                            Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))
                            Text(
                                text = noticeBody,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    is DetailPayload.Diary -> {
                        val item = payload.item
                        val subjectText = (parentUiStr(isHindi, item.subjectHi, item.subjectEn)).trim()
                        if (subjectText.isNotBlank() || item.hasAttachment) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
                            ) {
                                if (subjectText.isNotBlank()) {
                                    DesignStatusChip(
                                        text = subjectText,
                                        tone = StatusTone.INFO,
                                    )
                                }
                                if (item.hasAttachment) {
                                    DesignStatusChip(
                                        text = stringResource(R.string.diary_attachment_badge),
                                        tone = StatusTone.NEUTRAL,
                                        icon = Icons.Rounded.AttachFile,
                                        testTag = "detail_attachment_badge",
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))
                        }
                        Text(
                            text = parentUiStr(isHindi, item.titleHi, item.titleEn),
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
                            Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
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
                        val descriptionText = (parentUiStr(isHindi, item.descriptionHi, item.descriptionEn)).trim()
                        if (descriptionText.isNotBlank()) {
                            Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))
                            HorizontalDivider()
                            Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))
                            val segments = ParentDisplayFormatters.parseDiaryLines(descriptionText)
                            if (segments.any { it.prefix != null }) {
                                Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)) {
                                    segments.forEach { seg ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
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

                Spacer(modifier = Modifier.height(DesignTokens.Spacing.md))
                val meetingUrl = when (payload) {
                    is DetailPayload.Diary -> ScreenViewStateMappers.extractOnlineClassUrl(
                        parentUiStr(isHindi, payload.item.descriptionHi, payload.item.descriptionEn),
                    ) ?: ScreenViewStateMappers.extractOnlineClassUrl(payload.item.descriptionEn)
                    is DetailPayload.Notice -> ScreenViewStateMappers.extractOnlineClassUrl(
                        parentUiStr(isHindi, payload.item.bodyHi, payload.item.bodyEn),
                    )
                }
                if (meetingUrl != null) {
                    PrimaryButton(
                        text = stringResource(R.string.detail_join_class_button),
                        icon = Icons.Rounded.Videocam,
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(meetingUrl)))
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "detail_join_class_button",
                    )
                    Spacer(modifier = Modifier.height(DesignTokens.Spacing.xxs))
                    Text(
                        text = "${stringResource(R.string.detail_join_class_hint)} • $meetingUrl",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))
                }
                val shareText = when (payload) {
                    is DetailPayload.Diary -> LearningScheduleHelpers.buildShareDiaryText(payload.item, isHindi = isHindi)
                    is DetailPayload.Notice -> {
                        val item = payload.item
                        val title = parentUiStr(isHindi, item.titleHi, item.titleEn)
                        val body = parentUiStr(isHindi, item.bodyHi, item.bodyEn)
                        val date = ParentDisplayFormatters.formatDate(item.dateLabel, isHindi = isHindi)
                            .takeIf { it.isNotBlank() && it != "—" }
                        listOfNotNull(title, date, body.takeIf { it.isNotBlank() }).joinToString("\n\n")
                    }
                }
                if (payload is DetailPayload.Notice) {
                    val notice = payload.item
                    var acknowledged by remember(notice.id) {
                        mutableStateOf(ParentSuiteLocalPrefs.isCircularAcknowledged(context, notice.id))
                    }
                    if (acknowledged) {
                        DesignStatusChip(
                            text = stringResource(R.string.circular_acknowledged_badge),
                            tone = StatusTone.SUCCESS,
                            icon = Icons.Rounded.CheckCircle,
                            testTag = "detail_acknowledged_chip",
                        )
                    } else {
                        PrimaryButton(
                            text = stringResource(R.string.circular_acknowledge_button),
                            icon = Icons.Rounded.CheckCircle,
                            onClick = {
                                ParentSuiteLocalPrefs.markCircularAcknowledged(context, notice.id)
                                acknowledged = true
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "detail_acknowledge_circular_button",
                        )
                    }
                    Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
                    var pdfShareError by remember(notice.id) { mutableStateOf(false) }
                    SecondaryButton(
                        text = stringResource(R.string.circular_pdf_button),
                        icon = Icons.Rounded.PictureAsPdf,
                        onClick = {
                            val pdfBytes = ParentSchedulePdfExports.buildNoticeCircularPdfBytes(
                                childName = childName.trim().ifBlank { parentUiStr(isHindi, "अभिभावक", "Parent Guardian") },
                                schoolName = schoolName.trim().ifBlank { parentUiStr(isHindi, "विद्यालय सूचना", "School Circular") },
                                notice = notice,
                                acknowledged = acknowledged,
                                context = context,
                                isHindi = isHindi,
                            )
                            val shared = ParentReportPdfGenerator.writePdfAndShare(
                                context = context,
                                fileName = "Circular_${notice.id.ifBlank { "Notice" }}",
                                pdfBytes = pdfBytes,
                                chooserTitle = shareChooserTitle,
                                shareSubject = notice.titleEn.ifBlank { notice.titleHi },
                                shareText = shareText,
                            )
                            pdfShareError = !shared
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "detail_circular_pdf_button",
                    )
                    if (pdfShareError) {
                        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
                        StatusMessageBox(
                            tone = StatusTone.WARNING,
                            message = parentUiStr(isHindi, "PDF साझा करने के लिए कोई ऐप उपलब्ध नहीं है।", "Could not open a PDF app to share this circular."),
                        )
                    }
                    Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
                }
                SecondaryButton(
                    text = stringResource(R.string.detail_share_button),
                    icon = Icons.Rounded.Share,
                    onClick = {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }
                        runCatching {
                            context.startActivity(Intent.createChooser(sendIntent, shareChooserTitle))
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "detail_share_button",
                )
            }
        }
    }
}
