package com.example.parent.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class ParentCommunityPostItem(
    val id: String,
    val channel: String,
    val authorAlias: String,
    val body: String,
    val likes: Int,
    val groupTag: String = "General",
    val authorRole: String = "Parent",
    val createdAtMs: Long = 0L,
)

enum class ParentFeedbackCategory(
    val wireTag: String,
    val labelEn: String,
    val labelHi: String,
) {
    LEAVE("Leave Request", "Leave Request", "अवकाश अनुरोध"),
    ACADEMIC("Academic Feedback", "Academic Feedback", "शैक्षणिक फ़ीडबैक"),
    FEES("Fee Query", "Fee Query", "फ़ीस प्रश्न"),
    TRANSPORT("Bus Query", "Bus Query", "बस व रूट प्रश्न"),
    GENERAL("General Feedback", "General Desk", "सामान्य संदेश");

    companion object {
        fun fromTag(raw: String): ParentFeedbackCategory {
            val clean = raw.trim()
            return entries.firstOrNull {
                it.wireTag.equals(clean, ignoreCase = true) ||
                    it.labelHi.equals(clean, ignoreCase = true) ||
                    clean.contains(it.name, ignoreCase = true)
            } ?: GENERAL
        }
    }
}

enum class ParentRequestStatus(
    val labelEn: String,
    val labelHi: String,
) {
    PENDING("Sent to Office", "कार्यालय भेजा गया"),
    REVIEWING("Under Review", "समीक्षाधीन"),
    APPROVED("Approved", "स्वीकृत"),
    DECLINED("Declined", "अस्वीकृत"),
    FEE_DESK("Fee Desk Responded", "फ़ीस डेस्क उत्तर"),
    RESOLVED("Resolved", "समाधान पूर्ण");

    fun display(isHindi: Boolean): String = if (isHindi) labelHi else labelEn
}

data class FeedbackQuickTemplate(
    val chipEn: String,
    val chipHi: String,
    val bodyEn: String,
    val bodyHi: String,
    val category: ParentFeedbackCategory,
)

data class ParsedOfficeReply(
    val post: ParentCommunityPostItem,
    val status: ParentRequestStatus,
    val cleanMessage: String,
    val refCode: String?,
)

data class ParsedParentFeedbackThread(
    val post: ParentCommunityPostItem,
    val category: ParentFeedbackCategory,
    val ratingStars: Int?,
    val leaveDatesLabel: String?,
    val cleanMessage: String,
    val refCode: String?,
    val status: ParentRequestStatus,
    val replies: List<ParsedOfficeReply>,
)

object ParentFeedbackAndLeaveEngine {

    val quickTemplates: List<FeedbackQuickTemplate> = listOf(
        FeedbackQuickTemplate(
            chipEn = "Sick Leave",
            chipHi = "बीमारी अवकाश",
            bodyEn = "Requesting sick leave for my ward; missed classwork will be completed promptly.",
            bodyHi = "अस्वस्थता के कारण अवकाश का अनुरोध है; छूटा हुआ कक्षा कार्य समय पर पूरा कर लिया जाएगा।",
            category = ParentFeedbackCategory.LEAVE,
        ),
        FeedbackQuickTemplate(
            chipEn = "Family Leave",
            chipHi = "पारिवारिक अवकाश",
            bodyEn = "Requesting short family leave; kindly approve and mark leave in register.",
            bodyHi = "आवश्यक पारिवारिक कार्य हेतु अवकाश का अनुरोध है; कृपया रजिस्टर में अवकाश दर्ज करें।",
            category = ParentFeedbackCategory.LEAVE,
        ),
        FeedbackQuickTemplate(
            chipEn = "PTM Slot",
            chipHi = "PTM समय",
            bodyEn = "Prefer morning PTM discussion slot between 09:30 AM and 10:30 AM.",
            bodyHi = "PTM बैठक के लिए सुबह 09:30 से 10:30 बजे का समय उपयुक्त रहेगा।",
            category = ParentFeedbackCategory.ACADEMIC,
        ),
        FeedbackQuickTemplate(
            chipEn = "Bus Timing",
            chipHi = "बस समय",
            bodyEn = "Please confirm morning pickup ETA and stop wait timing for this route.",
            bodyHi = "कृपया इस रूट के लिए सुबह बस आने व स्टॉप पर रुकने का सही समय साझा करें।",
            category = ParentFeedbackCategory.TRANSPORT,
        ),
        FeedbackQuickTemplate(
            chipEn = "Fee Receipt",
            chipHi = "फ़ीस रसीद",
            bodyEn = "Kindly verify latest fee payment and update the digital receipt.",
            bodyHi = "कृपया हाल ही में किए गए फ़ीस भुगतान की पुष्टि कर डिजिटल रसीद अपडेट करें।",
            category = ParentFeedbackCategory.FEES,
        ),
    )

    fun isOfficeStaffReply(post: ParentCommunityPostItem): Boolean {
        val role = post.authorRole.trim()
        val body = post.body.trim()
        val nonParentRole = role.isNotBlank() &&
            !role.equals("Parent", ignoreCase = true) &&
            !role.equals("Driver", ignoreCase = true)
        return nonParentRole ||
            body.startsWith("[Approved", ignoreCase = true) ||
            body.startsWith("[Declined", ignoreCase = true) ||
            body.startsWith("[Reviewing", ignoreCase = true) ||
            body.startsWith("[Resolved", ignoreCase = true) ||
            body.startsWith("[Fee Desk", ignoreCase = true) ||
            body.startsWith("[Fee Follow", ignoreCase = true) ||
            body.startsWith("[Noted", ignoreCase = true) ||
            body.startsWith("[Reply", ignoreCase = true)
    }

    fun parseOfficeStatusFromBody(body: String): ParentRequestStatus {
        val trimmed = body.trim()
        return when {
            trimmed.startsWith("[Approved", ignoreCase = true) -> ParentRequestStatus.APPROVED
            trimmed.startsWith("[Declined", ignoreCase = true) -> ParentRequestStatus.DECLINED
            trimmed.startsWith("[Fee Desk", ignoreCase = true) ||
                trimmed.startsWith("[Fee Follow", ignoreCase = true) -> ParentRequestStatus.FEE_DESK
            trimmed.startsWith("[Resolved", ignoreCase = true) -> ParentRequestStatus.RESOLVED
            trimmed.startsWith("[Reviewing", ignoreCase = true) ||
                trimmed.startsWith("[Noted", ignoreCase = true) -> ParentRequestStatus.REVIEWING
            else -> ParentRequestStatus.REVIEWING
        }
    }

    private val refCodePattern = Regex("""\[Ref:([A-Za-z0-9_-]{4,16})]""", RegexOption.IGNORE_CASE)
    private val refCodeStripPattern = Regex("""\[Ref:[A-Za-z0-9_-]{4,16}]\s*""", RegexOption.IGNORE_CASE)

    fun extractRefCode(text: String): String? {
        val match = refCodePattern.find(text)
        return match?.groupValues?.getOrNull(1)
    }

    fun buildSubmittedFeedbackBody(
        category: ParentFeedbackCategory,
        ratingStars: Int,
        leaveDateRangeLabel: String?,
        refCode: String,
        message: String,
    ): String {
        val metaParts = buildList {
            add(category.wireTag)
            if (!leaveDateRangeLabel.isNullOrBlank()) add(leaveDateRangeLabel.trim())
            if (ratingStars in 1..5) add("${ratingStars}★")
        }.joinToString(" | ")
        return "[$metaParts] [Ref:$refCode] ${message.trim()}"
    }

    fun parseOfficeReply(post: ParentCommunityPostItem): ParsedOfficeReply {
        val raw = post.body.trim()
        val ref = extractRefCode(raw)
        val status = parseOfficeStatusFromBody(raw)
        val stripped = raw
            .replace(Regex("""^\[(Approved|Declined|Reviewing|Resolved|Fee Desk Checked|Fee Follow-Up|Noted by Office|Noted by Desk|Fee Desk Updated|Reply)]\s*""", RegexOption.IGNORE_CASE), "")
            .replace(refCodeStripPattern, "")
            .trim()
        return ParsedOfficeReply(
            post = post,
            status = status,
            cleanMessage = stripped.ifBlank { raw },
            refCode = ref,
        )
    }

    fun correlateFeedbackThreads(posts: List<ParentCommunityPostItem>): Pair<List<ParsedParentFeedbackThread>, List<ParsedOfficeReply>> {
        val feedbackPosts = posts.filter { it.channel == "Feedback & Leave" }.sortedByDescending { it.createdAtMs }
        val parentPosts = feedbackPosts.filter { !isOfficeStaffReply(it) }
        val officeReplies = feedbackPosts.filter { isOfficeStaffReply(it) }.map { parseOfficeReply(it) }
        val matchedReplyIds = mutableSetOf<String>()

        val threads = parentPosts.map { post ->
            val parsedMeta = parseParentPostMeta(post)
            val snippet = parsedMeta.cleanMessage.take(36).trim()
            val shortAuthor = post.authorAlias.substringBefore(" (").trim()
            val directMatches = officeReplies.filter { reply ->
                val rawBody = reply.post.body
                val timeCompatible = post.createdAtMs <= 0L || reply.post.createdAtMs <= 0L || reply.post.createdAtMs >= post.createdAtMs - 60_000L
                val fallbackRefs = buildSet {
                    if (!parsedMeta.refCode.isNullOrBlank()) add(parsedMeta.refCode.lowercase(Locale.US))
                    post.id.take(8).takeIf { it.length >= 4 }?.let { add(it.lowercase(Locale.US)) }
                    post.id.removePrefix("p_").take(6).takeIf { it.length >= 4 }?.let { add(it.lowercase(Locale.US)) }
                }
                val byRef = fallbackRefs.any { refLower ->
                    reply.refCode?.equals(refLower, ignoreCase = true) == true ||
                        rawBody.contains("[Ref:$refLower]", ignoreCase = true)
                }
                val byQuotedSnippet = snippet.length >= 8 && rawBody.contains(snippet, ignoreCase = true)
                val byAuthorAndGroup = shortAuthor.isNotBlank() &&
                    !shortAuthor.equals("Parent", ignoreCase = true) &&
                    !shortAuthor.equals("General Parent", ignoreCase = true) &&
                    rawBody.contains(shortAuthor, ignoreCase = true) &&
                    (post.groupTag.equals(reply.post.groupTag, ignoreCase = true) || post.groupTag == parsedMeta.category.wireTag)
                timeCompatible && (byRef || byQuotedSnippet || byAuthorAndGroup)
            }.sortedByDescending { it.post.createdAtMs }

            directMatches.forEach { matchedReplyIds += it.post.id }
            val latestStatus = directMatches.firstOrNull()?.status ?: ParentRequestStatus.PENDING
            ParsedParentFeedbackThread(
                post = post,
                category = parsedMeta.category,
                ratingStars = parsedMeta.ratingStars,
                leaveDatesLabel = parsedMeta.leaveDatesLabel,
                cleanMessage = parsedMeta.cleanMessage,
                refCode = parsedMeta.refCode,
                status = latestStatus,
                replies = directMatches,
            )
        }

        val standaloneReplies = officeReplies.filter { it.post.id !in matchedReplyIds }
        return threads to standaloneReplies
    }

    private data class ParsedPostMeta(
        val category: ParentFeedbackCategory,
        val ratingStars: Int?,
        val leaveDatesLabel: String?,
        val cleanMessage: String,
        val refCode: String?,
    )

    private fun parseParentPostMeta(post: ParentCommunityPostItem): ParsedPostMeta {
        var remaining = post.body.trim()
        var category = ParentFeedbackCategory.fromTag(post.groupTag)
        var stars: Int? = null
        var datesLabel: String? = null

        val leadingBracket = Regex("""^\[([^]]+)]\s*""").find(remaining)
        if (leadingBracket != null) {
            val content = leadingBracket.groupValues[1]
            if (!content.startsWith("Ref:", ignoreCase = true)) {
                remaining = remaining.removeRange(leadingBracket.range).trim()
                content.split("|").map { it.trim() }.filter { it.isNotEmpty() }.forEach { part ->
                    val starMatch = Regex("""^([1-5])★$""").find(part)
                    if (starMatch != null) {
                        stars = starMatch.groupValues[1].toIntOrNull()
                    } else if (part.contains("→") || part.contains(" - ") || Regex("""\d{1,2}\s+[A-Za-z]{3}""").containsMatchIn(part)) {
                        datesLabel = part
                    } else {
                        val cat = ParentFeedbackCategory.fromTag(part)
                        if (cat != ParentFeedbackCategory.GENERAL || part.equals("General Desk", ignoreCase = true)) {
                            category = cat
                        }
                    }
                }
            }
        }
        val ref = extractRefCode(remaining)
            ?: post.id.take(8).takeIf { it.length >= 4 }
            ?: post.id.removePrefix("p_").take(6).takeIf { it.isNotBlank() }
        remaining = remaining.replace(refCodeStripPattern, "").trim()
        return ParsedPostMeta(
            category = category,
            ratingStars = stars,
            leaveDatesLabel = datesLabel,
            cleanMessage = remaining.ifBlank { post.body.trim() },
            refCode = ref,
        )
    }

    fun parsePostsJson(raw: String?): List<ParentCommunityPostItem> {
        if (raw.isNullOrBlank()) {
            return listOf(
                ParentCommunityPostItem(
                    id = "p1",
                    channel = "Class Group",
                    authorAlias = "Guardian Rep (Parent)",
                    body = "Morning transport and science fair notes uploaded cleanly. #Academic #PTM",
                    likes = 3,
                    groupTag = "Class 8",
                    authorRole = "Parent",
                    createdAtMs = 1_700_000_002_000L,
                ),
                ParentCommunityPostItem(
                    id = "p2",
                    channel = "Cross-School Forum",
                    authorAlias = "Parent Mentor (Parent)",
                    body = "Balanced study schedule tips before term exams. #CoachingRank #DPP",
                    likes = 5,
                    groupTag = "Network",
                    authorRole = "Parent",
                    createdAtMs = 1_700_000_001_000L,
                ),
            )
        }
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        ParentCommunityPostItem(
                            id = o.optString("id"),
                            channel = o.optString("channel", "Class Group"),
                            authorAlias = o.optString("authorAlias", "Parent"),
                            body = o.optString("body"),
                            likes = o.optInt("likes", 0),
                            groupTag = o.optString("groupTag", "General"),
                            authorRole = o.optString("authorRole", "Parent"),
                            createdAtMs = o.optLong("createdAtMs", 0L),
                        ),
                    )
                }
            }.sortedByDescending { it.createdAtMs }
        }.getOrDefault(emptyList())
    }

    fun encodePostsJson(items: List<ParentCommunityPostItem>): String {
        val arr = JSONArray()
        items.sortedByDescending { it.createdAtMs }.take(40).forEach {
            arr.put(
                JSONObject().apply {
                    put("id", it.id)
                    put("channel", it.channel)
                    put("authorAlias", it.authorAlias)
                    put("body", it.body)
                    put("likes", it.likes)
                    put("groupTag", it.groupTag)
                    put("authorRole", it.authorRole)
                    put("createdAtMs", it.createdAtMs)
                },
            )
        }
        return arr.toString()
    }
}
