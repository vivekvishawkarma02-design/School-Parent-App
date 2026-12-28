package com.example.parent.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Reply
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.VideoCall
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.parent.data.ParentStudyResourceItem
import com.example.parent.data.ParentSuiteCloudSync
import com.example.parent.data.ParentSuiteLocalPrefs
import com.example.parent.data.ParentSyncedSuitePolicy
import com.example.parent.data.ParentVideoRoomItem
import kotlinx.coroutines.launch
import com.example.parent.model.ChildSummary
import com.example.parent.model.FeesSummary
import com.example.parent.ui.design.DesignKeyValueRow
import com.example.parent.ui.design.DesignStatusChip
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.FormField
import com.example.parent.ui.design.FormModalSheet
import com.example.parent.ui.design.InfoCard
import com.example.parent.ui.design.PrimaryButton
import com.example.parent.ui.design.SecondaryButton
import com.example.parent.ui.theme.ParentDisplayFormatters
import com.example.parent.ui.theme.StatusMessageBox
import com.example.parent.ui.theme.StatusTone
import org.json.JSONArray
import org.json.JSONObject

enum class ParentFeeCardStyle(
    val wire: String,
    val labelEn: String,
    val labelHi: String
) {
    CLASSIC("CLASSIC", "Classic", "क्लासिक"),
    MODERN("MODERN", "Modern Card", "मॉडर्न कार्ड"),
    MINIMAL("MINIMAL", "Minimal", "मिनिमल"),
    DIGITAL_QR("DIGITAL_QR", "Digital Pay", "डिजिटल पे");

    companion object {
        fun fromWire(raw: String?): ParentFeeCardStyle =
            entries.firstOrNull { it.wire == raw } ?: MODERN
    }
}

private data class ParentCommunityPostItem(
    val id: String,
    val channel: String,
    val authorAlias: String,
    val body: String,
    val likes: Int,
    val groupTag: String = "General",
    val authorRole: String = "Parent",
    val createdAtMs: Long = 0L
)

private val PARENT_SOCIAL_HASHTAGS = listOf(
    "#Academic", "#DPP", "#CoachingRank", "#Sports", "#PTM", "#BusAlert"
)

private fun isOfficeStaffReply(post: ParentCommunityPostItem): Boolean {
    val role = post.authorRole.trim()
    val body = post.body.trim()
    val nonParentRole = role.isNotBlank() &&
        !role.equals("Parent", ignoreCase = true) &&
        !role.equals("Driver", ignoreCase = true)
    return nonParentRole ||
        body.startsWith("[Approved", ignoreCase = true) ||
        body.startsWith("[Reviewing", ignoreCase = true) ||
        body.startsWith("[Resolved", ignoreCase = true) ||
        body.startsWith("[Fee Desk", ignoreCase = true) ||
        body.startsWith("[Reply", ignoreCase = true)
}

private fun parsePosts(raw: String?): List<ParentCommunityPostItem> {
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
                createdAtMs = 1_700_000_002_000L
            ),
            ParentCommunityPostItem(
                id = "p2",
                channel = "Cross-School Forum",
                authorAlias = "Parent Mentor (Parent)",
                body = "Balanced study + sleep schedule tips before term exams. #CoachingRank #DPP",
                likes = 5,
                groupTag = "Network",
                authorRole = "Parent",
                createdAtMs = 1_700_000_001_000L
            )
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
                        createdAtMs = o.optLong("createdAtMs", 0L)
                    )
                )
            }
        }.sortedByDescending { it.createdAtMs }
    }.getOrDefault(emptyList())
}

private fun encodePosts(items: List<ParentCommunityPostItem>): String {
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
            }
        )
    }
    return arr.toString()
}

internal fun answerParentAiQuery(
    query: String,
    summary: ChildSummary?,
    isHindi: Boolean
): String {
    val q = query.trim().lowercase()
    val childName = summary?.let { if (isHindi) it.child.nameHi else it.child.nameEn } ?: "Student"
    val cls = summary?.child?.className?.ifBlank { "Class" } ?: "Class"
    val attPct = summary?.attendanceSummary?.percentage ?: 0
    val dueText = summary?.feesSummary?.effectiveDuePaise?.let { ParentDisplayFormatters.formatRupeesFromPaise(it) } ?: "Rs. 0"

    return when {
        q.isBlank() -> if (isHindi) {
            "$childName ($cls) की उपस्थिति, फ़ीस, होमवर्क या परीक्षा के बारे में पूछें।"
        } else {
            "Ask about $childName ($cls): attendance, pending fees, study tips, or offline mode."
        }
        q.contains("fee") || q.contains("due") || q.contains("pay") || q.contains("फ़ीस") ->
            "$childName pending fee due: $dueText. Use Fees -> Digital Pay & Receipt Preview for UPI slip generation."
        q.contains("attend") || q.contains("present") || q.contains("उपस्थिति") ->
            "$childName current attendance rate is $attPct% across $cls."
        q.contains("video") || q.contains("call") || q.contains("ptm") ->
            "Parent PTM video rooms are controlled by your school admin and launch safely via encrypted HTTPS room links."
        q.contains("homework") || q.contains("diary") || q.contains("test") || q.contains("study") ->
            "Check Learning -> Homework & Child Wiki for daily revision cards and batch test-series summaries for $cls."
        else ->
            "$childName ($cls): Attendance $attPct%, Due Fees $dueText. Ask specifically about fees, attendance, PTM video, or study tips!"
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FeesMultiTemplateAndGatewayCard(
    feesSummary: FeesSummary,
    isHindi: Boolean,
    gatewayEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var style by remember {
        mutableStateOf(ParentFeeCardStyle.fromWire(ParentSuiteLocalPrefs.getFeeCardTemplate(context)))
    }
    var showPaySheet by remember { mutableStateOf(false) }

    val cardColor = when (style) {
        ParentFeeCardStyle.CLASSIC -> MaterialTheme.colorScheme.surface
        ParentFeeCardStyle.MODERN -> MaterialTheme.colorScheme.primaryContainer
        ParentFeeCardStyle.MINIMAL -> MaterialTheme.colorScheme.surface
        ParentFeeCardStyle.DIGITAL_QR -> MaterialTheme.colorScheme.secondaryContainer
    }

    InfoCard(
        elevated = style == ParentFeeCardStyle.MODERN,
        modifier = modifier.testTag("parent_fees_template_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = DesignTokens.Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
            ) {
                Icon(Icons.Rounded.ReceiptLong, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = if (isHindi) "फ़ीस कार्ड स्टाइल व ऑनलाइन पे" else "Fee Card Templates & Online Pay",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    softWrap = true,
                    overflow = TextOverflow.Ellipsis
                )
            }
            DesignStatusChip(
                text = if (isHindi) style.labelHi else style.labelEn,
                tone = StatusTone.INFO
            )
        }

        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
        ) {
            ParentFeeCardStyle.entries.forEach { tpl ->
                FilterChip(
                    selected = style == tpl,
                    onClick = {
                        style = tpl
                        ParentSuiteLocalPrefs.setFeeCardTemplate(context, tpl.wire)
                    },
                    label = { Text(if (isHindi) tpl.labelHi else tpl.labelEn) },
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
            }
        }

        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))

        val paidPaise = feesSummary.effectivePaidPaise.coerceAtLeast(0L)
        val duePaise = feesSummary.effectiveDuePaise.coerceAtLeast(0L)
        val totalPaise = paidPaise + duePaise
        val paidPct = if (totalPaise > 0L) ((paidPaise * 100L) / totalPaise).toInt().coerceIn(0, 100) else 100
        val previewBorder = when (style) {
            ParentFeeCardStyle.CLASSIC -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline)
            ParentFeeCardStyle.MODERN -> BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
            ParentFeeCardStyle.MINIMAL -> BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
            ParentFeeCardStyle.DIGITAL_QR -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary)
        }
        Surface(
            shape = when (style) {
                ParentFeeCardStyle.CLASSIC -> MaterialTheme.shapes.small
                else -> MaterialTheme.shapes.medium
            },
            color = cardColor,
            border = previewBorder,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("parent_fees_template_preview")
        ) {
            Column(
                modifier = Modifier.padding(DesignTokens.Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isHindi) {
                            "${style.labelHi} · रसीद प्रारूप"
                        } else {
                            "${style.labelEn} · Live Slip Layout"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = DesignTokens.Spacing.xs)
                    )
                    DesignStatusChip(
                        text = if (duePaise > 0L) {
                            if (isHindi) "UPI चेकआउट उपलब्ध" else "UPI Ready"
                        } else {
                            if (isHindi) "पूर्ण भुगतान" else "100% Paid"
                        },
                        tone = if (duePaise > 0L) StatusTone.INFO else StatusTone.SUCCESS
                    )
                }
                if (style == ParentFeeCardStyle.CLASSIC || style == ParentFeeCardStyle.MINIMAL) {
                    HorizontalDivider()
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${if (isHindi) "जमा" else "Paid"}: ${ParentDisplayFormatters.formatRupeesFromPaise(paidPaise)}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${if (isHindi) "शेष" else "Due"}: ${ParentDisplayFormatters.formatRupeesFromPaise(duePaise)}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = if (duePaise > 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                }
                LinearProgressIndicator(
                    progress = { paidPct / 100f },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = when (style) {
                        ParentFeeCardStyle.CLASSIC -> if (isHindi) "पारंपरिक डबल-बॉर्डर लेज़र रसीद (${paidPct}% पूर्ण)" else "Traditional ledger slip with formal header (${paidPct}% cleared)"
                        ParentFeeCardStyle.MODERN -> if (isHindi) "कार्ड बैज और प्रगति मीटर स्टाइल (${paidPct}% पूर्ण)" else "Rounded highlight card with live progress (${paidPct}% cleared)"
                        ParentFeeCardStyle.MINIMAL -> if (isHindi) "साफ़ और हल्की एक-लाइन तालिका (${paidPct}% पूर्ण)" else "Crisp minimalist hairline summary (${paidPct}% cleared)"
                        ParentFeeCardStyle.DIGITAL_QR -> if (isHindi) "त्वरित UPI भुगतान व डिजिटल संदर्भ पट्टी (${paidPct}% पूर्ण)" else "Digital UPI reference slip & instant checkout (${paidPct}% cleared)"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))

        SecondaryButton(
            text = if (!gatewayEnabled) {
                if (isHindi) "ऑनलाइन गेटवे स्कूल द्वारा नियंत्रित" else "Online Pay Restricted by Owner"
            } else if (isHindi) {
                "ऑनलाइन फ़ीस QR व रसीद देखें"
            } else {
                "UPI Checkout & Receipt Preview"
            },
            icon = Icons.Rounded.Payments,
            onClick = { if (gatewayEnabled) showPaySheet = true },
            enabled = gatewayEnabled,
            modifier = Modifier.fillMaxWidth(),
            testTag = "parent_open_fee_gateway_button"
        )
    }

    if (showPaySheet) {
        val payContext = LocalContext.current
        var upiVpaInput by remember { mutableStateOf("") }
        val dueRupees = (feesSummary.effectiveDuePaise / 100L).toInt().coerceAtLeast(0)
        val previewRef = "TXN-${dueRupees}-${System.currentTimeMillis() % 10000}"
        val upiUriString = remember(upiVpaInput, dueRupees, previewRef) {
            com.example.parent.model.ParentAnalyticsAndFocusEngine.buildUpiPaymentUriString(
                upiVpa = upiVpaInput,
                payeeName = "School Fee Desk",
                amountRupees = dueRupees,
                transactionNote = "Fee $previewRef"
            )
        }
        FormModalSheet(
            title = if (isHindi) "स्कूल ऑनलाइन भुगतान डेस्क" else "Online Payment & Receipt Preview",
            subtitle = if (isHindi) "स्कूल द्वारा अनुमोदित UPI रसीद" else "Owner-controlled UPI checkout flow",
            onDismissRequest = { showPaySheet = false },
            actions = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
                ) {
                    if (upiUriString != null) {
                        PrimaryButton(
                            text = if (isHindi) "UPI ऐप खोलें (₹$dueRupees)" else "Open UPI App (₹$dueRupees)",
                            icon = Icons.Rounded.Payments,
                            onClick = {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(upiUriString))
                                runCatching { payContext.startActivity(Intent.createChooser(intent, null)) }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    SecondaryButton(
                        text = if (isHindi) "ठीक है" else "Close",
                        onClick = { showPaySheet = false },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        ) {
            StatusMessageBox(
                tone = StatusTone.INFO,
                message = "Payable amount: ${ParentDisplayFormatters.formatRupeesFromPaise(feesSummary.effectiveDuePaise)}. Enter the school's official UPI ID to open your UPI app. Payment is marked paid only after School Office verification ($previewRef)."
            )
            Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
            FormField(
                value = upiVpaInput,
                onValueChange = { upiVpaInput = it.trim().take(64) },
                label = if (isHindi) "स्कूल UPI आईडी (उदा. school@upi)" else "School UPI ID (e.g. school@upi)",
                singleLine = true
            )
            Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
            DesignKeyValueRow(label = "Preview Ref", value = previewRef, valueFontWeight = FontWeight.Bold)
            DesignKeyValueRow(
                label = "Gateway Status",
                value = when {
                    dueRupees <= 0 -> "No Dues Pending"
                    upiUriString != null -> "Ready — Manual Office Verification"
                    else -> "Enter School UPI ID"
                }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParentCommunityAndAiModalSheet(
    summary: ChildSummary?,
    isHindi: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val orgId = summary?.child?.orgId.orEmpty()
    val schoolLabel = summary?.let { if (isHindi) it.child.schoolLabelHi else it.child.schoolLabelEn }.orEmpty()
    val classTag = summary?.child?.className?.ifBlank { "General" } ?: "General"
    var activeTab by remember { mutableIntStateOf(0) }
    var policy by remember(orgId) { mutableStateOf(ParentSyncedSuitePolicy()) }
    var posts by remember { mutableStateOf(parsePosts(ParentSuiteLocalPrefs.loadCommunityPostsJson(context))) }
    var studyResources by remember {
        mutableStateOf(
            listOf(
                ParentStudyResourceItem(
                    id = "seed_parent_card",
                    kind = "STUDY_CARD",
                    title = "Daily 5-Minute Active Recall",
                    subjectOrRoute = classTag,
                    body = "Have your child summarize today's favorite lesson in 3 clear points before opening notebooks."
                )
            )
        )
    }
    var videoRooms by remember { mutableStateOf<List<ParentVideoRoomItem>>(emptyList()) }
    val selectedQuizAnswers = remember { mutableStateMapOf<String, Int>() }
    var completedStudyIds by remember { mutableStateOf(ParentSuiteLocalPrefs.getCompletedStudyResourceIds(context)) }
    var selectedChannel by remember { mutableStateOf("Class Group") }
    var selectedHashtag by remember { mutableStateOf<String?>(null) }
    var feedbackTopic by remember { mutableStateOf("Academic Feedback") }
    var feedbackRating by remember { mutableStateOf(5) }
    var draftText by remember { mutableStateOf("") }
    var aiInput by remember { mutableStateOf("") }
    var aiOutput by remember { mutableStateOf(answerParentAiQuery("", summary, isHindi)) }

    LaunchedEffect(orgId) {
        if (orgId.isNotBlank()) {
            ParentSuiteCloudSync.tryRegisterGuardianSuiteAccess(
                context = context,
                orgId = orgId,
                childKey = if (summary?.child?.isDemo == false) summary.child.id else ""
            )
            ParentSuiteCloudSync.fetchSuitePolicy(context, orgId).onSuccess { remote ->
                policy = remote
                ParentSuiteLocalPrefs.setSchoolDefaultUiPattern(context, remote.uiPattern)
            }
            ParentSuiteCloudSync.fetchStudyResources(context, orgId).onSuccess { remoteRes ->
                if (remoteRes.isNotEmpty()) studyResources = remoteRes
            }
            ParentSuiteCloudSync.fetchVideoRooms(context, orgId).onSuccess { remoteRooms ->
                videoRooms = remoteRooms
            }
            ParentSuiteCloudSync.fetchCommunityPosts(context, orgId, policy.allowCrossSchoolNetwork).onSuccess { remotePosts ->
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
                            createdAtMs = it.createdAtMs
                        )
                    }.sortedByDescending { it.createdAtMs }
                    posts = mapped
                    ParentSuiteLocalPrefs.saveCommunityPostsJson(context, encodePosts(mapped))
                }
            }
        }
    }

    FormModalSheet(
        title = if (isHindi) "अभिभावक कम्युनिटी, AI व वीडियो PTM" else "Community Groups, AI Helper & PTM Video",
        subtitle = summary?.let { "${it.child.nameEn} · ${it.child.className}" },
        onDismissRequest = onDismiss,
        testTag = "parent_community_ai_sheet",
        actions = {
            PrimaryButton(
                text = if (isHindi) "बंद करें" else "Done",
                onClick = onDismiss
            )
        }
    ) {
        if (policy.announcementBanner.isNotBlank()) {
            StatusMessageBox(tone = StatusTone.INFO, message = policy.announcementBanner)
            Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
        ) {
            listOf("Class Chat", "Parent AI", "Video & Calls", "Study Hub").forEachIndexed { idx, label ->
                FilterChip(
                    selected = activeTab == idx,
                    onClick = { activeTab = idx },
                    label = { Text(label) },
                    leadingIcon = {
                        Icon(
                            imageVector = when (idx) {
                                0 -> Icons.Rounded.Forum
                                1 -> Icons.Rounded.AutoAwesome
                                2 -> Icons.Rounded.VideoCall
                                else -> Icons.Rounded.MenuBook
                            },
                            contentDescription = null
                        )
                    },
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = DesignTokens.Spacing.xs))

        when (activeTab) {
            0 -> {
                if (!policy.allowParentCommunityAccess) {
                    StatusMessageBox(
                        tone = StatusTone.WARNING,
                        message = "Community channels are currently restricted by the School Owner."
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                        verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
                    ) {
                        listOf("Class Group", "Feedback & Leave", "School Notice", "Transport Alert", "Cross-School Forum").forEach { ch ->
                            if (ch == "Cross-School Forum" && !policy.allowCrossSchoolNetwork) return@forEach
                            FilterChip(
                                selected = selectedChannel == ch,
                                onClick = { selectedChannel = ch },
                                label = { Text(ch) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("parent_channel_${ch.lowercase().replace(' ', '_')}")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                        verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
                    ) {
                        FilterChip(
                            selected = selectedHashtag == null,
                            onClick = { selectedHashtag = null },
                            label = { Text(if (isHindi) "सभी #टैग" else "All Topics") },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                        PARENT_SOCIAL_HASHTAGS.forEach { tag ->
                            FilterChip(
                                selected = selectedHashtag == tag,
                                onClick = { selectedHashtag = if (selectedHashtag == tag) null else tag },
                                label = { Text(tag) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            )
                        }
                    }
                    if (selectedChannel == "Feedback & Leave") {
                        val feedbackPostsAll = posts.filter { it.channel == "Feedback & Leave" }
                        val submittedFeedbackCount = feedbackPostsAll.count { !isOfficeStaffReply(it) }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
                        ) {
                            listOf("Academic Feedback", "Leave Request", "Fee Query", "Bus Query").forEach { topic ->
                                FilterChip(
                                    selected = feedbackTopic == topic,
                                    onClick = { feedbackTopic = topic },
                                    label = { Text(topic) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xxs))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
                        ) {
                            listOf(
                                "Sick Leave" to "Requesting sick leave for tomorrow; will complete missed homework.",
                                "Family Leave" to "Requesting 1-day family leave; kindly approve.",
                                "PTM Slot" to "Prefer morning PTM slot between 09:30 and 10:30.",
                                "Bus Stop" to "Please update pickup note regarding bus stop wait timing.",
                                "Fee Receipt" to "Kindly verify latest fee payment and issue receipt."
                            ).forEach { (chipLabel, templateText) ->
                                FilterChip(
                                    selected = false,
                                    onClick = { draftText = templateText.take(200) },
                                    label = { Text(chipLabel) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
                        Text(
                            text = if (isHindi) {
                                "कैंपस अनुभव रेटिंग: $feedbackRating★ · भेजे गए फ़ीडबैक: $submittedFeedbackCount"
                            } else {
                                "Campus Rating: $feedbackRating★ · Sent to Desk: $submittedFeedbackCount"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
                        ) {
                            (5 downTo 1).forEach { stars ->
                                FilterChip(
                                    selected = feedbackRating == stars,
                                    onClick = { feedbackRating = stars },
                                    label = { Text("${stars}★") },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("parent_feedback_rating_$stars")
                                )
                            }
                        }
                    }
                    val channelFiltered = posts
                        .filter { it.channel == selectedChannel }
                        .filter { post ->
                            val tag = selectedHashtag ?: return@filter true
                            post.body.contains(tag, ignoreCase = true) ||
                                post.groupTag.contains(tag.removePrefix("#"), ignoreCase = true)
                        }
                        .sortedByDescending { it.createdAtMs }
                    val officeReplies = if (selectedChannel == "Feedback & Leave") {
                        channelFiltered.filter { isOfficeStaffReply(it) }
                    } else {
                        emptyList()
                    }
                    val visiblePosts = if (selectedChannel == "Feedback & Leave") {
                        channelFiltered.filter { !isOfficeStaffReply(it) }.ifEmpty { channelFiltered }
                    } else {
                        channelFiltered
                    }.take(8)
                    val shownReplyIds = mutableSetOf<String>()
                    visiblePosts.forEach { post ->
                        val shortAuthor = post.authorAlias.substringBefore(" (").trim()
                        val matchedReply = if (selectedChannel == "Feedback & Leave") {
                            officeReplies.firstOrNull { reply ->
                                reply.id !in shownReplyIds && (
                                    (shortAuthor.isNotBlank() && reply.body.contains(shortAuthor, ignoreCase = true)) ||
                                        (post.groupTag != "General" && reply.groupTag.equals(post.groupTag, ignoreCase = true))
                                    )
                            } ?: officeReplies.firstOrNull { it.id !in shownReplyIds }
                        } else {
                            null
                        }
                        matchedReply?.let { shownReplyIds += it.id }
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = DesignTokens.Spacing.xxs)
                        ) {
                            Column(
                                modifier = Modifier.padding(DesignTokens.Spacing.sm),
                                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${post.authorAlias} · ${post.channel}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(text = post.body, style = MaterialTheme.typography.bodySmall)
                                    }
                                    if (selectedChannel != "School Notice" && selectedChannel != "Transport Alert") {
                                        IconButton(
                                            onClick = {
                                                val handle = post.authorAlias.substringBefore(" (").trim()
                                                if (handle.isNotBlank()) draftText = "@$handle ${draftText.trimStart()}"
                                            },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(Icons.Rounded.Reply, contentDescription = "Reply to ${post.authorAlias}")
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            val next = posts.map { if (it.id == post.id) it.copy(likes = it.likes + 1) else it }
                                            posts = next
                                            ParentSuiteLocalPrefs.saveCommunityPostsJson(context, encodePosts(next))
                                            coroutineScope.launch {
                                                ParentSuiteCloudSync.likeCommunityPost(
                                                    context = context,
                                                    orgId = orgId,
                                                    postId = post.id,
                                                    isCrossSchool = post.channel == "Cross-School Forum"
                                                )
                                            }
                                        },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Rounded.ThumbUp, contentDescription = "Like post ${post.likes}")
                                    }
                                }
                                if (matchedReply != null) {
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(DesignTokens.Spacing.xs),
                                            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs)
                                        ) {
                                            DesignStatusChip(
                                                text = if (isHindi) "स्कूल डेस्क उत्तर" else "School Office Reply",
                                                tone = StatusTone.SUCCESS
                                            )
                                            Text(
                                                text = "${matchedReply.authorAlias}: ${matchedReply.body}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (selectedChannel == "Feedback & Leave") {
                        officeReplies.filter { it.id !in shownReplyIds }.take(4).forEach { reply ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = DesignTokens.Spacing.xxs)
                            ) {
                                Column(
                                    modifier = Modifier.padding(DesignTokens.Spacing.sm),
                                    verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs)
                                ) {
                                    DesignStatusChip(
                                        text = if (isHindi) "स्कूल डेस्क उत्तर" else "School Office Reply",
                                        tone = StatusTone.SUCCESS
                                    )
                                    Text(
                                        text = "${reply.authorAlias}: ${reply.body}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                    }
                    if (selectedChannel != "School Notice" && selectedChannel != "Transport Alert") {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
                        ) {
                            PARENT_SOCIAL_HASHTAGS.take(4).forEach { tag ->
                                FilterChip(
                                    selected = draftText.contains(tag, ignoreCase = true),
                                    onClick = {
                                        if (!draftText.contains(tag, ignoreCase = true)) {
                                            draftText = "${draftText.trimEnd()} $tag".trimStart().take(200)
                                        }
                                    },
                                    label = { Text(tag) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                        }
                        FormField(
                            value = draftText,
                            onValueChange = { draftText = it.take(200) },
                            label = if (selectedChannel == "Feedback & Leave") {
                                if (isHindi) "$feedbackTopic स्कूल को भेजें" else "Submit $feedbackTopic to School Desk"
                            } else if (isHindi) {
                                "नया संदेश या प्रश्न लिखें"
                            } else {
                                "Ask a class question or post"
                            },
                            singleLine = false
                        )
                        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
                        PrimaryButton(
                            text = if (selectedChannel == "Feedback & Leave") {
                                if (isHindi) "स्कूल डेस्क को भेजें" else "Send to School Desk"
                            } else if (isHindi) {
                                "पोस्ट करें"
                            } else {
                                "Post to Group"
                            },
                            icon = Icons.AutoMirrored.Rounded.Send,
                            onClick = {
                                if (draftText.isNotBlank()) {
                                    val textToSend = draftText.trim()
                                    val isCross = selectedChannel == "Cross-School Forum"
                                    val isFeedback = selectedChannel == "Feedback & Leave"
                                    val wireChannel = when {
                                        isCross -> "network"
                                        isFeedback -> "parents"
                                        else -> "group"
                                    }
                                    val effectiveBody = if (isFeedback) "[$feedbackTopic | ${feedbackRating}★] $textToSend" else textToSend
                                    val nowMs = System.currentTimeMillis()
                                    val newPost = ParentCommunityPostItem(
                                        id = "p_$nowMs",
                                        channel = selectedChannel,
                                        authorAlias = "$classTag Parent (Parent)",
                                        body = effectiveBody,
                                        likes = 0,
                                        groupTag = if (isFeedback) feedbackTopic else classTag,
                                        authorRole = "Parent",
                                        createdAtMs = nowMs
                                    )
                                    val next = listOf(newPost) + posts
                                    posts = next
                                    ParentSuiteLocalPrefs.saveCommunityPostsJson(context, encodePosts(next))
                                    draftText = ""
                                    if (orgId.isNotBlank()) {
                                        coroutineScope.launch {
                                            ParentSuiteCloudSync.publishCommunityPost(
                                                context = context,
                                                orgId = orgId,
                                                schoolName = schoolLabel,
                                                classTag = if (isFeedback) feedbackTopic else classTag,
                                                authorName = "$classTag Parent",
                                                body = effectiveBody,
                                                isCrossSchool = isCross,
                                                wireChannelOverride = wireChannel
                                            )
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else if (visiblePosts.isEmpty()) {
                        StatusMessageBox(
                            tone = StatusTone.INFO,
                            message = if (isHindi) "इस चैनल पर अभी कोई लाइव अपडेट नहीं है।" else "No live updates posted in this channel yet."
                        )
                    }
                }
            }

            1 -> {
                FormField(
                    value = aiInput,
                    onValueChange = { aiInput = it.take(160) },
                    label = if (isHindi) "AI सहायक से पूछें" else "Ask Parent AI (fees, attendance, study tip)",
                    singleLine = false
                )
                Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
                PrimaryButton(
                    text = if (isHindi) "उत्तर देखें" else "Ask Assistant",
                    icon = Icons.Rounded.AutoAwesome,
                    onClick = { aiOutput = answerParentAiQuery(aiInput, summary, isHindi) },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
                StatusMessageBox(tone = StatusTone.INFO, message = aiOutput)
            }

            2 -> {
                if (!policy.allowParentVideoPtm) {
                    StatusMessageBox(
                        tone = StatusTone.WARNING,
                        message = "Video PTM rooms are currently paused by the School Owner."
                    )
                } else {
                    if (videoRooms.isNotEmpty()) {
                        videoRooms.take(6).forEach { room ->
                            val isAudio = ParentSuiteCloudSync.isAudioRoomTopic(room.topic)
                            val badge = ParentSuiteCloudSync.roomModeBadge(room.topic, isHindi)
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = DesignTokens.Spacing.xxs)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(DesignTokens.Spacing.sm),
                                    verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
                                ) {
                                    DesignStatusChip(
                                        text = badge,
                                        tone = if (isAudio) StatusTone.SUCCESS else StatusTone.INFO,
                                        icon = if (isAudio) Icons.Rounded.PhoneInTalk else Icons.Rounded.VideoCall
                                    )
                                    Text(text = room.topic, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
                                    ) {
                                        Text(
                                            text = "Host: ${room.createdByName} · Code: ${room.roomCode}",
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 2,
                                            softWrap = true,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .align(Alignment.CenterVertically)
                                                .padding(end = DesignTokens.Spacing.xs)
                                        )
                                        SecondaryButton(
                                            text = if (isHindi) "जुड़ें" else "Join",
                                            onClick = {
                                                runCatching {
                                                    context.startActivity(
                                                        Intent(Intent.ACTION_VIEW, ParentSuiteCloudSync.resolveLaunchUri(room))
                                                    )
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        val roomCode = "PTM_${summary?.child?.className?.replace(Regex("[^A-Za-z0-9]"), "").orEmpty().ifBlank { "CLASS" }}"
                        val roomUrl = "https://meet.jit.si/StudySuite_$roomCode"
                        StatusMessageBox(
                            tone = StatusTone.INFO,
                            message = "Join school-controlled PTM & Live Doubt Video Room: $roomCode"
                        )
                        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
                        SecondaryButton(
                            text = if (isHindi) "वीडियो रूम खोलें" else "Join PTM Video Room",
                            icon = Icons.Rounded.VideoCall,
                            onClick = {
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(roomUrl))) }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            else -> {
                if (!policy.studyToolsEnabled) {
                    StatusMessageBox(
                        tone = StatusTone.WARNING,
                        message = "Study flashcards and polls are paused by your school administrator."
                    )
                } else {
                    Text(
                        text = if (isHindi) {
                            "स्कूल द्वारा साझा किए गए फ्लैशकार्ड, क्विज़ और पोल (${completedStudyIds.size} पूर्ण):"
                        } else {
                            "Teacher-shared Study Flashcards, Quizzes & Polls (${completedStudyIds.size} done):"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
                    studyResources.take(6).forEach { res ->
                        val isDone = res.id in completedStudyIds
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = DesignTokens.Spacing.xxs)
                        ) {
                            Column(
                                modifier = Modifier.padding(DesignTokens.Spacing.sm),
                                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${res.subjectOrRoute} · ${res.kind.replace('_', ' ')}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = DesignTokens.Spacing.xs)
                                    )
                                    if (isDone) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = "Completed", tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                Text(text = res.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(text = res.body, style = MaterialTheme.typography.bodySmall)
                                if (res.quizOptions.isNotEmpty()) {
                                    val picked = selectedQuizAnswers[res.id]
                                    res.quizOptions.forEachIndexed { idx, opt ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    selectedQuizAnswers[res.id] = idx
                                                    ParentSuiteLocalPrefs.markStudyResourceCompleted(context, res.id)
                                                    completedStudyIds = ParentSuiteLocalPrefs.getCompletedStudyResourceIds(context)
                                                },
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            RadioButton(
                                                selected = picked == idx,
                                                onClick = {
                                                    selectedQuizAnswers[res.id] = idx
                                                    ParentSuiteLocalPrefs.markStudyResourceCompleted(context, res.id)
                                                    completedStudyIds = ParentSuiteLocalPrefs.getCompletedStudyResourceIds(context)
                                                }
                                            )
                                            Text(text = opt, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                    if (picked != null && res.correctOptionIdx >= 0) {
                                        val isRight = picked == res.correctOptionIdx
                                        DesignStatusChip(
                                            text = if (isRight) "Great answer!" else "Option ${res.correctOptionIdx + 1} is highlighted",
                                            tone = if (isRight) StatusTone.SUCCESS else StatusTone.INFO
                                        )
                                    }
                                } else {
                                    SecondaryButton(
                                        text = if (isDone) "Reviewed ✓" else "Mark Reviewed",
                                        onClick = {
                                            ParentSuiteLocalPrefs.markStudyResourceCompleted(context, res.id)
                                            completedStudyIds = ParentSuiteLocalPrefs.getCompletedStudyResourceIds(context)
                                        }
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
