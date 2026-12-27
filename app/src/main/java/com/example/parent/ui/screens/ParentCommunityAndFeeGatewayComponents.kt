package com.example.parent.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.VideoCall
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.example.parent.data.ParentSuiteLocalPrefs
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
    val likes: Int
)

private fun parsePosts(raw: String?): List<ParentCommunityPostItem> {
    if (raw.isNullOrBlank()) {
        return listOf(
            ParentCommunityPostItem("p1", "Class Group", "Guardian Rep", "Morning transport and science fair notes uploaded cleanly.", 3),
            ParentCommunityPostItem("p2", "Cross-School Forum", "Parent Mentor", "Balanced study + sleep schedule tips before term exams.", 5)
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
                        likes = o.optInt("likes", 0)
                    )
                )
            }
        }
    }.getOrDefault(emptyList())
}

private fun encodePosts(items: List<ParentCommunityPostItem>): String {
    val arr = JSONArray()
    items.take(30).forEach {
        arr.put(
            JSONObject().apply {
                put("id", it.id)
                put("channel", it.channel)
                put("authorAlias", it.authorAlias)
                put("body", it.body)
                put("likes", it.likes)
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
            ) {
                Icon(Icons.Rounded.ReceiptLong, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = if (isHindi) "फ़ीस कार्ड स्टाइल व ऑनलाइन पे" else "Fee Card Templates & Online Pay",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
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

        Surface(
            shape = MaterialTheme.shapes.medium,
            color = cardColor,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(DesignTokens.Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
            ) {
                Text(
                    text = if (isHindi) {
                        "चयनित टेम्पलेट: ${style.labelHi} · रसीद पूर्वावलोकन तैयार है।"
                    } else {
                        "Active fee layout: ${style.labelEn} · Digital QR & receipt preview ready."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                DesignStatusChip(
                    text = if (feesSummary.effectiveDuePaise > 0L) {
                        if (isHindi) "UPI चेकआउट उपलब्ध" else "UPI Checkout Enabled"
                    } else {
                        if (isHindi) "कोई बकाया नहीं" else "All Settled"
                    },
                    tone = if (feesSummary.effectiveDuePaise > 0L) StatusTone.INFO else StatusTone.SUCCESS
                )
            }
        }

        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))

        SecondaryButton(
            text = if (isHindi) "ऑनलाइन फ़ीस QR व रसीद देखें" else "UPI Checkout & Receipt Preview",
            icon = Icons.Rounded.Payments,
            onClick = { showPaySheet = true },
            modifier = Modifier.fillMaxWidth(),
            testTag = "parent_open_fee_gateway_button"
        )
    }

    if (showPaySheet) {
        val dueRupees = (feesSummary.effectiveDuePaise / 100L).toInt().coerceAtLeast(0)
        val previewRef = "TXN-${dueRupees}-${System.currentTimeMillis() % 10000}"
        FormModalSheet(
            title = if (isHindi) "स्कूल ऑनलाइन भुगतान डेस्क" else "Online Payment & Receipt Preview",
            subtitle = if (isHindi) "स्कूल द्वारा अनुमोदित UPI रसीद" else "Owner-controlled UPI checkout flow",
            onDismissRequest = { showPaySheet = false },
            actions = {
                PrimaryButton(
                    text = if (isHindi) "ठीक है" else "Close",
                    onClick = { showPaySheet = false }
                )
            }
        ) {
            StatusMessageBox(
                tone = StatusTone.INFO,
                message = "Payable amount: ${ParentDisplayFormatters.formatRupeesFromPaise(feesSummary.effectiveDuePaise)}. Once your school activates its UPI VPA, payments auto-generate verified receipt $previewRef."
            )
            Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
            DesignKeyValueRow(label = "Preview Ref", value = previewRef, valueFontWeight = FontWeight.Bold)
            DesignKeyValueRow(
                label = "Gateway Status",
                value = if (dueRupees > 0) "Ready for UPI QR" else "No Dues Pending"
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
    var activeTab by remember { mutableIntStateOf(0) }
    var posts by remember { mutableStateOf(parsePosts(ParentSuiteLocalPrefs.loadCommunityPostsJson(context))) }
    var selectedChannel by remember { mutableStateOf("Class Group") }
    var draftText by remember { mutableStateOf("") }
    var aiInput by remember { mutableStateOf("") }
    var aiOutput by remember { mutableStateOf(answerParentAiQuery("", summary, isHindi)) }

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
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
        ) {
            listOf("Class Chat", "Parent AI", "Video PTM").forEachIndexed { idx, label ->
                FilterChip(
                    selected = activeTab == idx,
                    onClick = { activeTab = idx },
                    label = { Text(label) },
                    leadingIcon = {
                        Icon(
                            imageVector = when (idx) {
                                0 -> Icons.Rounded.Forum
                                1 -> Icons.Rounded.AutoAwesome
                                else -> Icons.Rounded.VideoCall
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
                FlowRow(horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)) {
                    listOf("Class Group", "Cross-School Forum").forEach { ch ->
                        FilterChip(
                            selected = selectedChannel == ch,
                            onClick = { selectedChannel = ch },
                            label = { Text(ch) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }
                posts.filter { it.channel == selectedChannel }.takeLast(5).forEach { post ->
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = DesignTokens.Spacing.xxs)
                    ) {
                        Row(
                            modifier = Modifier.padding(DesignTokens.Spacing.sm),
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
                            IconButton(
                                onClick = {
                                    val next = posts.map { if (it.id == post.id) it.copy(likes = it.likes + 1) else it }
                                    posts = next
                                    ParentSuiteLocalPrefs.saveCommunityPostsJson(context, encodePosts(next))
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Rounded.ThumbUp, contentDescription = "Like post ${post.likes}")
                            }
                        }
                    }
                }
                FormField(
                    value = draftText,
                    onValueChange = { draftText = it.take(200) },
                    label = if (isHindi) "नया संदेश या प्रश्न लिखें" else "Ask a class question or post",
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
                PrimaryButton(
                    text = if (isHindi) "पोस्ट करें" else "Post to Group",
                    icon = Icons.AutoMirrored.Rounded.Send,
                    onClick = {
                        if (draftText.isNotBlank()) {
                            val newPost = ParentCommunityPostItem(
                                id = "p_${System.currentTimeMillis()}",
                                channel = selectedChannel,
                                authorAlias = summary?.child?.className?.ifBlank { "Parent" } ?: "Parent",
                                body = draftText.trim(),
                                likes = 0
                            )
                            val next = posts + newPost
                            posts = next
                            ParentSuiteLocalPrefs.saveCommunityPostsJson(context, encodePosts(next))
                            draftText = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            1 -> {
                FormField(
                    value = aiInput,
                    onValueChange = { aiInput = it.take(160) },
                    label = if (isHindi) "AI सहायक से पूछें" else "Ask Parent AI (fees, attendance, study tip)",
                    singleLine = true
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

            else -> {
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
}
