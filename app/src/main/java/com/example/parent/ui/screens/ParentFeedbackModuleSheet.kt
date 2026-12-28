package com.example.parent.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import com.example.parent.data.ParentSuiteCloudSync
import com.example.parent.data.ParentSuiteLocalPrefs
import com.example.parent.model.ChildSummary
import com.example.parent.model.ParentCommunityPostItem
import com.example.parent.model.ParentFeedbackAndLeaveEngine
import com.example.parent.model.ParentFeedbackCategory
import com.example.parent.model.ParentRequestStatus
import com.example.parent.ui.design.DesignStatusChip
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.FormField
import com.example.parent.ui.design.FormModalSheet
import com.example.parent.ui.design.LocalizedDatePickerField
import com.example.parent.ui.design.PrimaryButton
import com.example.parent.ui.theme.ParentDisplayFormatters
import com.example.parent.ui.theme.StatusMessageBox
import com.example.parent.ui.theme.StatusTone
import kotlinx.coroutines.launch

private enum class FeedbackFilterMode { ALL, PENDING, REPLIED, LEAVE }

@Composable
fun ParentFeedbackModalSheet(
    summary: ChildSummary?,
    isHindi: Boolean,
    initialCategory: ParentFeedbackCategory = ParentFeedbackCategory.LEAVE,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val orgId = summary?.child?.orgId.orEmpty()
    var posts by remember {
        mutableStateOf(ParentFeedbackAndLeaveEngine.parsePostsJson(ParentSuiteLocalPrefs.loadCommunityPostsJson(context)))
    }

    LaunchedEffect(orgId) {
        if (orgId.isNotBlank()) {
            ParentSuiteCloudSync.fetchCommunityPosts(context, orgId, includeCrossSchool = false).onSuccess { remotePosts ->
                if (remotePosts.isNotEmpty()) {
                    val mapped = remotePosts.map {
                        ParentCommunityPostItem(
                            id = it.id,
                            channel = it.channel,
                            authorAlias = it.authorAlias,
                            body = it.body,
                            likes = it.likes,
                            groupTag = it.groupTag,
                            authorRole = it.authorRole,
                            createdAtMs = it.createdAtMs,
                        )
                    }.sortedByDescending { it.createdAtMs }
                    posts = mapped
                    ParentSuiteLocalPrefs.saveCommunityPostsJson(context, ParentFeedbackAndLeaveEngine.encodePostsJson(mapped))
                }
            }
        }
    }

    val subtitle = summary?.child?.let { child ->
        val name = child.displayName(isHindi)
        val cls = child.className.ifBlank { "Class" }
        "$name · $cls"
    }

    FormModalSheet(
        title = if (isHindi) "अभिभावक फ़ीडबैक व अवकाश डेस्क" else "Feedback, Leave & Office Desk",
        subtitle = subtitle,
        onDismissRequest = onDismiss,
        testTag = "parent_feedback_modal_sheet",
        actions = {
            PrimaryButton(
                text = if (isHindi) "बंद करें" else "Done",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                testTag = "parent_feedback_close_button",
            )
        },
    ) {
        ParentFeedbackDeskContent(
            summary = summary,
            posts = posts,
            onPostsUpdated = { updated ->
                posts = updated
                ParentSuiteLocalPrefs.saveCommunityPostsJson(context, ParentFeedbackAndLeaveEngine.encodePostsJson(updated))
            },
            isHindi = isHindi,
            initialCategory = initialCategory,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParentFeedbackDeskContent(
    summary: ChildSummary?,
    posts: List<ParentCommunityPostItem>,
    onPostsUpdated: (List<ParentCommunityPostItem>) -> Unit,
    isHindi: Boolean,
    initialCategory: ParentFeedbackCategory = ParentFeedbackCategory.ACADEMIC,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val orgId = summary?.child?.orgId.orEmpty()
    val schoolLabel = summary?.child?.displaySchool(isHindi).orEmpty()
    val classTag = summary?.child?.className?.ifBlank { "General" } ?: "General"
    val childName = summary?.child?.displayName(isHindi).orEmpty()

    var selectedCategory by rememberSaveable { mutableStateOf(initialCategory) }
    var feedbackRating by rememberSaveable { mutableIntStateOf(5) }
    var leaveFromMs by rememberSaveable { mutableStateOf<Long?>(null) }
    var leaveToMs by rememberSaveable { mutableStateOf<Long?>(null) }
    var draftText by rememberSaveable { mutableStateOf("") }
    var filterMode by rememberSaveable { mutableStateOf(FeedbackFilterMode.ALL) }
    var submitStatus by remember { mutableStateOf<Pair<StatusTone, String>?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    val (threads, standaloneReplies) = remember(posts) {
        ParentFeedbackAndLeaveEngine.correlateFeedbackThreads(posts)
    }

    val filteredThreads = remember(threads, filterMode) {
        when (filterMode) {
            FeedbackFilterMode.ALL -> threads
            FeedbackFilterMode.PENDING -> threads.filter { it.status == ParentRequestStatus.PENDING }
            FeedbackFilterMode.REPLIED -> threads.filter { it.replies.isNotEmpty() || it.status != ParentRequestStatus.PENDING }
            FeedbackFilterMode.LEAVE -> threads.filter { it.category == ParentFeedbackCategory.LEAVE }
        }.take(10)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("parent_feedback_desk_content"),
        verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
    ) {
        submitStatus?.let { (tone, msg) ->
            StatusMessageBox(
                tone = tone,
                message = msg,
                testTag = "parent_feedback_submit_status",
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
        ) {
            ParentFeedbackCategory.entries.forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(if (isHindi) cat.labelHi else cat.labelEn) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("parent_feedback_category_${cat.name.lowercase()}"),
                )
            }
        }

        if (selectedCategory == ParentFeedbackCategory.LEAVE) {
            LocalizedDatePickerField(
                label = if (isHindi) "अवकाश प्रारंभ तिथि" else "Leave Start Date",
                selectedEpochMs = leaveFromMs,
                onDateSelected = { leaveFromMs = it },
                isHindi = isHindi,
                testTag = "parent_leave_from_date",
            )
            LocalizedDatePickerField(
                label = if (isHindi) "अवकाश समाप्ति तिथि" else "Leave End Date",
                selectedEpochMs = leaveToMs,
                onDateSelected = { leaveToMs = it },
                isHindi = isHindi,
                testTag = "parent_leave_to_date",
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
        ) {
            ParentFeedbackAndLeaveEngine.quickTemplates.forEach { tmpl ->
                FilterChip(
                    selected = false,
                    onClick = {
                        selectedCategory = tmpl.category
                        draftText = (if (isHindi) tmpl.bodyHi else tmpl.bodyEn).take(200)
                    },
                    label = { Text(if (isHindi) tmpl.chipHi else tmpl.chipEn) },
                    modifier = Modifier.minimumInteractiveComponentSize(),
                )
            }
        }

        Text(
            text = if (isHindi) {
                "कैंपस अनुभव रेटिंग: $feedbackRating★ · कुल अनुरोध: ${threads.size}"
            } else {
                "Campus Experience: $feedbackRating★ · Total Requests: ${threads.size}"
            },
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
        ) {
            (5 downTo 1).forEach { stars ->
                FilterChip(
                    selected = feedbackRating == stars,
                    onClick = { feedbackRating = stars },
                    label = { Text("${stars}★") },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("parent_feedback_rating_$stars"),
                )
            }
        }

        FormField(
            value = draftText,
            onValueChange = { draftText = it.take(200) },
            label = if (isHindi) {
                "${selectedCategory.labelHi} संदेश लिखें"
            } else {
                "Write ${selectedCategory.labelEn} for School Desk"
            },
            helperText = "${draftText.length}/200",
            singleLine = false,
            testTag = "parent_feedback_input",
        )

        PrimaryButton(
            text = if (isHindi) "स्कूल डेस्क को भेजें" else "Send to School Desk",
            icon = Icons.AutoMirrored.Rounded.Send,
            enabled = !isSubmitting && draftText.isNotBlank(),
            onClick = {
                val clean = draftText.trim()
                if (clean.isEmpty()) return@PrimaryButton
                val nowMs = System.currentTimeMillis()
                val refCode = nowMs.toString(36).uppercase().takeLast(6)
                val rangeText = buildLeaveRangeLabel(leaveFromMs, leaveToMs, isHindi)
                val fullMessage = if (childName.isNotBlank() && !clean.contains(childName, ignoreCase = true)) {
                    "$childName: $clean"
                } else {
                    clean
                }
                val encodedBody = ParentFeedbackAndLeaveEngine.buildSubmittedFeedbackBody(
                    category = selectedCategory,
                    ratingStars = feedbackRating,
                    leaveDateRangeLabel = rangeText,
                    refCode = refCode,
                    message = fullMessage,
                )
                val authorLabel = if (childName.isNotBlank()) "$childName Parent (Parent)" else "$classTag Parent (Parent)"
                val newPost = ParentCommunityPostItem(
                    id = "p_$nowMs",
                    channel = "Feedback & Leave",
                    authorAlias = authorLabel,
                    body = encodedBody,
                    likes = 0,
                    groupTag = selectedCategory.wireTag,
                    authorRole = "Parent",
                    createdAtMs = nowMs,
                )
                onPostsUpdated(listOf(newPost) + posts)
                draftText = ""
                if (orgId.isBlank()) {
                    submitStatus = StatusTone.INFO to if (isHindi) {
                        "ड्राफ्ट डिवाइस पर सहेजा गया (संदर्भ $refCode)। लाइव सिंक के लिए स्कूल लिंक करें।"
                    } else {
                        "Saved on device (Ref $refCode). Link a live school to sync with office desk."
                    }
                } else {
                    isSubmitting = true
                    coroutineScope.launch {
                        val res = ParentSuiteCloudSync.publishCommunityPost(
                            context = context,
                            orgId = orgId,
                            schoolName = schoolLabel,
                            classTag = selectedCategory.wireTag,
                            authorName = if (childName.isNotBlank()) "$childName Parent" else "$classTag Parent",
                            body = encodedBody,
                            isCrossSchool = false,
                            wireChannelOverride = "parents",
                        )
                        isSubmitting = false
                        submitStatus = if (res.isSuccess) {
                            StatusTone.SUCCESS to if (isHindi) {
                                "संदेश स्कूल डेस्क तक पहुँच गया (संदर्भ $refCode)।"
                            } else {
                                "Sent to School Office Desk (Ref $refCode)."
                            }
                        } else {
                            StatusTone.WARNING to if (isHindi) {
                                "क्लाउड सिंक नहीं हो सका — डिवाइस पर सुरक्षित (संदर्भ $refCode)।"
                            } else {
                                "Saved locally — cloud sync pending (Ref $refCode)."
                            }
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            testTag = "parent_feedback_submit_button",
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = DesignTokens.Spacing.xs))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
        ) {
            listOf(
                FeedbackFilterMode.ALL to (if (isHindi) "सभी (${threads.size})" else "All (${threads.size})"),
                FeedbackFilterMode.PENDING to (if (isHindi) "प्रतीक्षारत" else "Pending"),
                FeedbackFilterMode.REPLIED to (if (isHindi) "उत्तर प्राप्त" else "Replied"),
                FeedbackFilterMode.LEAVE to (if (isHindi) "अवकाश" else "Leave"),
            ).forEach { (mode, label) ->
                FilterChip(
                    selected = filterMode == mode,
                    onClick = { filterMode = mode },
                    label = { Text(label) },
                    modifier = Modifier.minimumInteractiveComponentSize(),
                )
            }
        }

        if (filteredThreads.isEmpty()) {
            StatusMessageBox(
                tone = StatusTone.INFO,
                message = if (isHindi) {
                    "इस फ़िल्टर में अभी कोई फ़ीडबैक या अवकाश अनुरोध नहीं है।"
                } else {
                    "No feedback or leave requests under this filter yet."
                },
            )
        } else {
            filteredThreads.forEach { thread ->
                val statusTone = when (thread.status) {
                    ParentRequestStatus.APPROVED, ParentRequestStatus.RESOLVED -> StatusTone.SUCCESS
                    ParentRequestStatus.DECLINED -> StatusTone.DANGER
                    ParentRequestStatus.FEE_DESK, ParentRequestStatus.REVIEWING -> StatusTone.INFO
                    ParentRequestStatus.PENDING -> StatusTone.WARNING
                }
                val timeLabel = if (thread.post.createdAtMs > 0L) {
                    ParentDisplayFormatters.formatDateTimeMs(thread.post.createdAtMs, isHindi = isHindi)
                } else {
                    ""
                }
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("parent_feedback_thread_${thread.post.id}"),
                ) {
                    Column(
                        modifier = Modifier.padding(DesignTokens.Spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
                        ) {
                            DesignStatusChip(
                                text = if (isHindi) thread.category.labelHi else thread.category.labelEn,
                                tone = StatusTone.INFO,
                            )
                            DesignStatusChip(
                                text = thread.status.display(isHindi),
                                tone = statusTone,
                            )
                            thread.ratingStars?.let { s ->
                                DesignStatusChip(text = "${s}★", tone = StatusTone.NEUTRAL)
                            }
                        }
                        if (!thread.leaveDatesLabel.isNullOrBlank()) {
                            Text(
                                text = if (isHindi) "अवधि: ${thread.leaveDatesLabel}" else "Dates: ${thread.leaveDatesLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Text(
                            text = thread.cleanMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (timeLabel.isNotBlank()) {
                            Text(
                                text = if (thread.refCode != null) "$timeLabel · #${thread.refCode}" else timeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        thread.replies.forEach { reply ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(DesignTokens.Spacing.xs),
                                    verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
                                ) {
                                    DesignStatusChip(
                                        text = "${if (isHindi) "स्कूल डेस्क" else "School Office"} · ${reply.status.display(isHindi)}",
                                        tone = when (reply.status) {
                                            ParentRequestStatus.APPROVED, ParentRequestStatus.RESOLVED -> StatusTone.SUCCESS
                                            ParentRequestStatus.DECLINED -> StatusTone.DANGER
                                            else -> StatusTone.INFO
                                        },
                                    )
                                    Text(
                                        text = "${reply.post.authorAlias}: ${reply.cleanMessage}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (standaloneReplies.isNotEmpty()) {
            Spacer(modifier = Modifier.height(DesignTokens.Spacing.xxs))
            standaloneReplies.take(4).forEach { reply ->
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(DesignTokens.Spacing.xs),
                        verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
                    ) {
                        DesignStatusChip(
                            text = "${if (isHindi) "कार्यालय सूचना" else "Office Update"} · ${reply.status.display(isHindi)}",
                            tone = StatusTone.INFO,
                        )
                        Text(
                            text = "${reply.post.authorAlias}: ${reply.cleanMessage}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }
        }
    }
}

private fun buildLeaveRangeLabel(fromMs: Long?, toMs: Long?, isHindi: Boolean): String? {
    val from = fromMs?.let { ParentDisplayFormatters.formatDateMs(it, isHindi = isHindi, compact = true) }?.takeIf { it.isNotBlank() }
    val to = toMs?.let { ParentDisplayFormatters.formatDateMs(it, isHindi = isHindi, compact = true) }?.takeIf { it.isNotBlank() }
    return when {
        from != null && to != null && from != to -> "$from → $to"
        from != null -> from
        to != null -> to
        else -> null
    }
}
