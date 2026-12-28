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
import com.example.parent.model.ChildSummary
import com.example.parent.model.FeesSummary
import com.example.parent.model.ParentCommunityPostItem
import com.example.parent.model.ParentFeedbackAndLeaveEngine
import kotlinx.coroutines.launch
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

private val PARENT_SOCIAL_HASHTAGS = listOf(
    "#Academic", "#DPP", "#CoachingRank", "#Sports", "#PTM", "#BusAlert"
)

internal fun answerParentAiQuery(
    query: String,
    summary: ChildSummary?,
    isHindi: Boolean
): String {
    val q = query.trim().lowercase()
    val childName = summary?.let { if (isHindi) it.child.nameHi else it.child.nameEn }
        ?: if (isHindi) "छात्र" else "Student"
    val cls = summary?.child?.className?.ifBlank { if (isHindi) "कक्षा" else "Class" }
        ?: if (isHindi) "कक्षा" else "Class"
    val attPct = summary?.attendanceSummary?.percentage ?: 0
    val dueText = summary?.feesSummary?.effectiveDuePaise?.let { ParentDisplayFormatters.formatRupeesFromPaise(it) } ?: "₹0"

    return when {
        q.isBlank() -> if (isHindi) {
            "$childName ($cls) की उपस्थिति, फ़ीस, होमवर्क या परीक्षा के बारे में पूछें।"
        } else {
            "Ask about $childName ($cls): attendance, pending fees, study tips, or offline mode."
        }
        q.contains("fee") || q.contains("due") || q.contains("pay") || q.contains("फ़ीस") -> if (isHindi) {
            "$childName की शेष फ़ीस: $dueText। UPI रसीद और भुगतान प्रमाण भेजने के लिए फ़ीस → डिजिटल पे खोलें।"
        } else {
            "$childName pending fee due: $dueText. Use Fees -> Digital Pay & Receipt Preview to open UPI or send UTR proof."
        }
        q.contains("attend") || q.contains("present") || q.contains("उपस्थिति") -> if (isHindi) {
            "$cls में $childName की वर्तमान उपस्थिति $attPct% है।"
        } else {
            "$childName current attendance rate is $attPct% across $cls."
        }
        q.contains("video") || q.contains("call") || q.contains("ptm") || q.contains("बैठक") -> if (isHindi) {
            "अभिभावक PTM वीडियो रूम स्कूल व्यवस्थापक द्वारा नियंत्रित होते हैं और सुरक्षित HTTPS लिंक से खुलते हैं।"
        } else {
            "Parent PTM video rooms are controlled by your school admin and launch safely via encrypted HTTPS room links."
        }
        q.contains("homework") || q.contains("diary") || q.contains("test") || q.contains("study") || q.contains("होमवर्क") -> if (isHindi) {
            "$cls के दैनिक रिवीज़न कार्ड और टेस्ट-सीरीज़ सारांश के लिए लर्निंग → होमवर्क व चाइल्ड विकि देखें।"
        } else {
            "Check Learning -> Homework & Child Wiki for daily revision cards and batch test-series summaries for $cls."
        }
        else -> if (isHindi) {
            "$childName ($cls): उपस्थिति $attPct%, शेष फ़ीस $dueText। फ़ीस, उपस्थिति, PTM वीडियो या पढ़ाई टिप्स के बारे में पूछें!"
        } else {
            "$childName ($cls): Attendance $attPct%, Due Fees $dueText. Ask specifically about fees, attendance, PTM video, or study tips!"
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FeesMultiTemplateAndGatewayCard(
    feesSummary: FeesSummary,
    isHindi: Boolean,
    gatewayEnabled: Boolean = true,
    orgId: String = "",
    childName: String = "",
    schoolName: String = "",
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
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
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
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs)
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
        val payScope = rememberCoroutineScope()
        var upiVpaInput by remember { mutableStateOf("") }
        var utrInput by remember { mutableStateOf("") }
        var isSubmittingProof by remember { mutableStateOf(false) }
        var proofStatus by remember { mutableStateOf<Pair<StatusTone, String>?>(null) }
        val dueRupees = (feesSummary.effectiveDuePaise / 100L).toInt().coerceAtLeast(0)
        val previewRef = remember(dueRupees) {
            "TXN-${dueRupees}-${(System.currentTimeMillis() % 10000).toString().padStart(4, '0')}"
        }
        val studentLabel = childName.ifBlank { if (isHindi) "छात्र" else "Student" }
        val upiUriString = remember(upiVpaInput, dueRupees, previewRef, schoolName) {
            com.example.parent.model.ParentAnalyticsAndFocusEngine.buildUpiPaymentUriString(
                upiVpa = upiVpaInput,
                payeeName = schoolName.ifBlank { "School Fee Desk" },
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
                    if (orgId.isNotBlank() && dueRupees > 0) {
                        SecondaryButton(
                            text = if (isSubmittingProof) {
                                if (isHindi) "भेजा जा रहा है..." else "Submitting..."
                            } else if (isHindi) {
                                "स्कूल डेस्क को भुगतान प्रमाण भेजें"
                            } else {
                                "Submit Payment Proof to School Desk"
                            },
                            icon = Icons.AutoMirrored.Rounded.Send,
                            enabled = !isSubmittingProof && utrInput.trim().length >= 4,
                            onClick = {
                                val cleanUtr = utrInput.trim().take(40)
                                // Deliberately NO leading '[' so Main SuiteErpInsightsEngine.matchPaymentIntentsToStudents matches it.
                                val proofBody = com.example.parent.util.ParentShareExport.formatFeeNoticeBody(
                                    childName = studentLabel,
                                    refCode = previewRef,
                                    amountRupees = dueRupees,
                                    utr = cleanUtr,
                                    isHindi = isHindi,
                                )
                                isSubmittingProof = true
                                proofStatus = null
                                payScope.launch {
                                    ParentSuiteCloudSync.publishCommunityPost(
                                        context = payContext,
                                        orgId = orgId,
                                        schoolName = schoolName,
                                        classTag = "Fee Proof",
                                        authorName = "$studentLabel Parent",
                                        body = proofBody,
                                        isCrossSchool = false,
                                        wireChannelOverride = "parents"
                                    ).onSuccess {
                                        proofStatus = StatusTone.SUCCESS to if (isHindi) {
                                            "यह केवल स्कूल को सूचना है ($previewRef); भुगतान की पुष्टि स्कूल करेगा।"
                                        } else {
                                            "Notice sent to school ($previewRef). This is only a notice; payment confirmation is done by the school."
                                        }
                                        utrInput = ""
                                    }.onFailure { err ->
                                        proofStatus = StatusTone.WARNING to if (isHindi) {
                                            "भेजा नहीं जा सका: ${err.message ?: "ऑफ़लाइन"}"
                                        } else {
                                            "Could not send proof: ${err.message ?: "Offline"}"
                                        }
                                    }
                                    isSubmittingProof = false
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("parent_submit_fee_proof_button")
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
                message = if (isHindi) {
                    "देय राशि: ${ParentDisplayFormatters.formatRupeesFromPaise(feesSummary.effectiveDuePaise)}। यह केवल स्कूल को सूचना भेजने की सुविधा है; भुगतान की पुष्टि स्कूल करेगा ($previewRef)।"
                } else {
                    "Payable amount: ${ParentDisplayFormatters.formatRupeesFromPaise(feesSummary.effectiveDuePaise)}. Enter the school's official UPI ID to open your UPI app. This is only a notice to the school; payment confirmation is done by the school ($previewRef)."
                }
            )
            Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
            FormField(
                value = upiVpaInput,
                onValueChange = { upiVpaInput = it.trim().take(64) },
                label = if (isHindi) "स्कूल UPI आईडी (उदा. school@upi)" else "School UPI ID (e.g. school@upi)",
                singleLine = true
            )
            if (orgId.isNotBlank() && dueRupees > 0) {
                Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
                FormField(
                    value = utrInput,
                    onValueChange = { utrInput = it.trim().take(40) },
                    label = if (isHindi) "UTR / लेनदेन संख्या (भुगतान के बाद)" else "UTR / Reference No. (after paying)",
                    singleLine = true
                )
            }
            proofStatus?.let { (tone, msg) ->
                Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
                StatusMessageBox(tone = tone, message = msg, testTag = "parent_fee_proof_status")
            }
            Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
            DesignKeyValueRow(
                label = if (isHindi) "संदर्भ कोड" else "Preview Ref",
                value = previewRef,
                valueFontWeight = FontWeight.Bold
            )
            DesignKeyValueRow(
                label = if (isHindi) "गेटवे स्थिति" else "Gateway Status",
                value = when {
                    dueRupees <= 0 -> if (isHindi) "कोई बकाया नहीं" else "No Dues Pending"
                    upiUriString != null -> if (isHindi) "तैयार — पुष्टि स्कूल करेगा" else "Ready — Confirmed by School Only"
                    else -> if (isHindi) "स्कूल UPI आईडी दर्ज करें" else "Enter School UPI ID"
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
    var posts by remember(orgId) {
        mutableStateOf(
            ParentFeedbackAndLeaveEngine.parsePostsJson(
                ParentSuiteLocalPrefs.loadCommunityPostsJson(context, orgId)
            )
        )
    }
    var postFeedback by remember(orgId) { mutableStateOf<Pair<StatusTone, String>?>(null) }
    var studyResources by remember(orgId, classTag, isHindi) {
        mutableStateOf(
            listOf(
                ParentStudyResourceItem(
                    id = "seed_parent_card",
                    kind = "STUDY_CARD",
                    title = if (isHindi) "दैनिक 5-मिनट सक्रिय रिवीज़न" else "Daily 5-Minute Active Recall",
                    subjectOrRoute = classTag,
                    body = if (isHindi) {
                        "कॉपी खोलने से पहले बच्चे से आज के पसंदीदा पाठ के 3 मुख्य बिंदु पूछें।"
                    } else {
                        "Have your child summarize today's favorite lesson in 3 clear points before opening notebooks."
                    }
                )
            )
        )
    }
    var videoRooms by remember { mutableStateOf<List<ParentVideoRoomItem>>(emptyList()) }
    val selectedQuizAnswers = remember { mutableStateMapOf<String, Int>() }
    var completedStudyIds by remember { mutableStateOf(ParentSuiteLocalPrefs.getCompletedStudyResourceIds(context)) }
    var selectedChannel by remember { mutableStateOf("Class Group") }
    var selectedHashtag by remember { mutableStateOf<String?>(null) }
    var draftText by remember { mutableStateOf("") }
    var aiInput by remember { mutableStateOf("") }
    var aiOutput by remember { mutableStateOf(answerParentAiQuery("", summary, isHindi)) }

    LaunchedEffect(orgId) {
        if (orgId.isNotBlank()) {
            var syncErr = false
            ParentSuiteCloudSync.tryRegisterGuardianSuiteAccess(
                context = context,
                orgId = orgId,
            ).onFailure {
                syncErr = true
            }
            var crossEnabled = policy.allowCrossSchoolNetwork
            ParentSuiteCloudSync.fetchSuitePolicy(context, orgId).onSuccess { remote ->
                policy = remote
                crossEnabled = remote.allowCrossSchoolNetwork
                ParentSuiteLocalPrefs.setSchoolDefaultUiPattern(context, remote.uiPattern)
            }.onFailure { syncErr = true }
            ParentSuiteCloudSync.fetchStudyResources(context, orgId).onSuccess { remoteRes ->
                studyResources = remoteRes
            }.onFailure { syncErr = true }
            ParentSuiteCloudSync.fetchVideoRooms(context, orgId).onSuccess { remoteRooms ->
                videoRooms = remoteRooms
            }.onFailure { syncErr = true }
            ParentSuiteCloudSync.fetchCommunityPosts(context, orgId, crossEnabled).onSuccess { remotePosts ->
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
                ParentSuiteLocalPrefs.saveCommunityPostsJson(context, ParentFeedbackAndLeaveEngine.encodePostsJson(mapped), orgId)
            }.onFailure { syncErr = true }
            if (syncErr) {
                postFeedback = StatusTone.WARNING to if (isHindi) {
                    "क्लाउड अपडेट अभी उपलब्ध नहीं — स्थानीय डेटा दिख रहा है।"
                } else {
                    "Cloud sync unavailable — showing cached data."
                }
            }
        }
    }

    FormModalSheet(
        title = if (isHindi) "अभिभावक कम्युनिटी, AI व वीडियो PTM" else "Community Groups, AI Helper & PTM Video",
        subtitle = summary?.let { "${it.child.displayName(isHindi)} · ${it.child.className}" },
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
        postFeedback?.let { (tone, msg) ->
            StatusMessageBox(tone = tone, message = msg, testTag = "parent_community_feedback_banner")
            Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
        }
        val visibleTabs = buildList {
            add(0 to if (isHindi) "समूह चैट" else "Class Chat")
            if (policy.allowParentAiHelper) {
                add(1 to if (isHindi) "AI सहायक" else "Parent AI")
            }
            add(2 to if (isHindi) "वीडियो व कॉल" else "Video & Calls")
            add(3 to if (isHindi) "स्टडी हब" else "Study Hub")
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
        ) {
            visibleTabs.forEach { (tabId, label) ->
                FilterChip(
                    selected = activeTab == tabId,
                    onClick = { activeTab = tabId },
                    label = { Text(label) },
                    leadingIcon = {
                        Icon(
                            imageVector = when (tabId) {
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
                        message = if (isHindi) "स्कूल प्रमुख द्वारा कम्युनिटी चैनल अस्थायी रूप से सीमित हैं।" else "Community channels are currently restricted by the School Owner."
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                        verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
                    ) {
                        listOf(
                            "Class Group" to (if (isHindi) "कक्षा समूह" else "Class Group"),
                            "Feedback & Leave" to (if (isHindi) "फ़ीडबैक व अवकाश" else "Feedback & Leave"),
                            "School Notice" to (if (isHindi) "स्कूल सूचना" else "School Notice"),
                            "Transport Alert" to (if (isHindi) "बस अलर्ट" else "Transport Alert"),
                            "Cross-School Forum" to (if (isHindi) "साझा फ़ोरम" else "Cross-School Forum")
                        ).forEach { (chWire, chLabel) ->
                            if (chWire == "Cross-School Forum" && !policy.allowCrossSchoolNetwork) return@forEach
                            FilterChip(
                                selected = selectedChannel == chWire,
                                onClick = { selectedChannel = chWire },
                                label = { Text(chLabel) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("parent_channel_${chWire.lowercase().replace(' ', '_')}")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
                    if (selectedChannel == "Feedback & Leave") {
                        ParentFeedbackDeskContent(
                            summary = summary,
                            posts = posts,
                            onPostsUpdated = { updated ->
                                posts = updated
                                ParentSuiteLocalPrefs.saveCommunityPostsJson(context, ParentFeedbackAndLeaveEngine.encodePostsJson(updated), orgId)
                            },
                            isHindi = isHindi,
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
                        ) {
                            FilterChip(
                                selected = selectedHashtag == null,
                                onClick = { selectedHashtag = null },
                                label = { Text(if (isHindi) "सभी विषय" else "All Topics") },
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
                        val channelFiltered = posts
                            .filter { it.channel == selectedChannel }
                            .filter { post ->
                                val tag = selectedHashtag ?: return@filter true
                                post.body.contains(tag, ignoreCase = true) ||
                                    post.groupTag.contains(tag.removePrefix("#"), ignoreCase = true)
                            }
                            .sortedByDescending { it.createdAtMs }
                            .take(8)
                        channelFiltered.forEach { post ->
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
                                    Text(
                                        text = "${post.authorAlias} · ${post.channel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(text = post.body, style = MaterialTheme.typography.bodySmall)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                                        verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs)
                                    ) {
                                        if (selectedChannel != "School Notice" && selectedChannel != "Transport Alert" && selectedChannel != "Cross-School Forum") {
                                            IconButton(
                                                onClick = {
                                                    val handle = post.authorAlias.substringBefore(" (").trim()
                                                    if (handle.isNotBlank()) draftText = "@$handle ${draftText.trimStart()}"
                                                },
                                                modifier = Modifier.minimumInteractiveComponentSize()
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Reply,
                                                    contentDescription = if (isHindi) "${post.authorAlias} को उत्तर दें" else "Reply to ${post.authorAlias}"
                                                )
                                            }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = {
                                                    val next = posts.map { if (it.id == post.id) it.copy(likes = it.likes + 1) else it }
                                                    posts = next
                                                    ParentSuiteLocalPrefs.saveCommunityPostsJson(context, ParentFeedbackAndLeaveEngine.encodePostsJson(next), orgId)
                                                    coroutineScope.launch {
                                                        runCatching {
                                                            ParentSuiteCloudSync.likeCommunityPost(
                                                                context = context,
                                                                orgId = orgId,
                                                                postId = post.id,
                                                                isCrossSchool = post.channel == "Cross-School Forum"
                                                            )
                                                        }.onFailure {
                                                            postFeedback = StatusTone.WARNING to if (isHindi) "लाइक सिंक नहीं हो सका।" else "Could not sync like."
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.minimumInteractiveComponentSize()
                                            ) {
                                                Icon(
                                                    Icons.Rounded.ThumbUp,
                                                    contentDescription = if (isHindi) "पसंद करें (${post.likes})" else "Like post (${post.likes})"
                                                )
                                            }
                                            if (post.likes > 0) {
                                                Text(
                                                    text = "${post.likes}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (selectedChannel == "Cross-School Forum") {
                            StatusMessageBox(
                                tone = StatusTone.INFO,
                                message = if (isHindi) {
                                    "साझा नेटवर्क फ़ोरम अभिभावकों के लिए केवल पढ़ने योग्य है। प्रश्न भेजने के लिए 'कक्षा समूह' या 'फ़ीडबैक व अवकाश' चुनें।"
                                } else {
                                    "Cross-School Forum is read-only for parent accounts. Use Class Group or Feedback & Leave to post."
                                }
                            )
                        } else if (selectedChannel != "School Notice" && selectedChannel != "Transport Alert") {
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
                                label = if (isHindi) "नया संदेश या प्रश्न लिखें" else "Ask a class question or post",
                                helperText = "${draftText.length}/200",
                                singleLine = false
                            )
                            Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
                            PrimaryButton(
                                text = if (isHindi) "पोस्ट करें" else "Post to Group",
                                icon = Icons.AutoMirrored.Rounded.Send,
                                onClick = {
                                    if (draftText.isNotBlank()) {
                                        val textToSend = draftText.trim()
                                        val nowMs = System.currentTimeMillis()
                                        val newPost = ParentCommunityPostItem(
                                            id = "p_$nowMs",
                                            channel = selectedChannel,
                                            authorAlias = "$classTag Parent (Parent)",
                                            body = textToSend,
                                            likes = 0,
                                            groupTag = classTag,
                                            authorRole = "Parent",
                                            createdAtMs = nowMs
                                        )
                                        if (orgId.isNotBlank()) {
                                            coroutineScope.launch {
                                                ParentSuiteCloudSync.publishCommunityPost(
                                                    context = context,
                                                    orgId = orgId,
                                                    schoolName = schoolLabel,
                                                    classTag = classTag,
                                                    authorName = "$classTag Parent",
                                                    body = textToSend,
                                                    isCrossSchool = false,
                                                    wireChannelOverride = "group"
                                                ).onSuccess { createdId ->
                                                    val saved = newPost.copy(id = createdId)
                                                    val next = listOf(saved) + posts
                                                    posts = next
                                                    ParentSuiteLocalPrefs.saveCommunityPostsJson(context, ParentFeedbackAndLeaveEngine.encodePostsJson(next), orgId)
                                                    draftText = ""
                                                    postFeedback = StatusTone.SUCCESS to if (isHindi) "संदेश समूह में साझा किया गया।" else "Posted to class group."
                                                }.onFailure { err ->
                                                    postFeedback = StatusTone.WARNING to if (isHindi) {
                                                        "संदेश भेजा नहीं जा सका: ${err.message ?: "ऑफ़लाइन"}"
                                                    } else {
                                                        "Could not post: ${err.message ?: "Offline"}"
                                                    }
                                                }
                                            }
                                        } else {
                                            val next = listOf(newPost) + posts
                                            posts = next
                                            ParentSuiteLocalPrefs.saveCommunityPostsJson(context, ParentFeedbackAndLeaveEngine.encodePostsJson(next), orgId)
                                            draftText = ""
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else if (channelFiltered.isEmpty()) {
                            StatusMessageBox(
                                tone = StatusTone.INFO,
                                message = if (isHindi) "इस चैनल पर अभी कोई लाइव अपडेट नहीं है।" else "No live updates posted in this channel yet."
                            )
                        }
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
                        message = if (isHindi) "वीडियो PTM रूम अभी स्कूल प्रमुख द्वारा अस्थायी रूप से बंद हैं।" else "Video PTM rooms are currently paused by the School Owner."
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
                                            text = if (isHindi) {
                                                "होस्ट: ${room.createdByName} · कोड: ${room.roomCode}"
                                            } else {
                                                "Host: ${room.createdByName} · Code: ${room.roomCode}"
                                            },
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
                                                val ok = runCatching {
                                                    context.startActivity(
                                                        Intent(Intent.ACTION_VIEW, ParentSuiteCloudSync.resolveLaunchUri(room))
                                                    )
                                                }.isSuccess
                                                if (!ok) {
                                                    postFeedback = StatusTone.WARNING to if (isHindi) "लिंक खोलने के लिए कोई ऐप नहीं मिला।" else "No app available to open meeting link."
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        StatusMessageBox(
                            tone = StatusTone.INFO,
                            message = if (isHindi) {
                                "अभी स्कूल प्रमुख द्वारा कोई सक्रिय वीडियो PTM रूम नहीं खोला गया है। रूम शुरू होने पर यहाँ दिखेगा।"
                            } else {
                                "No active school-hosted PTM video room right now. Rooms appear here once started by your school."
                            }
                        )
                    }
                }
            }

            else -> {
                if (!policy.studyToolsEnabled) {
                    StatusMessageBox(
                        tone = StatusTone.WARNING,
                        message = if (isHindi) "अध्ययन फ़्लैशकार्ड व पोल अभी स्कूल व्यवस्थापक द्वारा रोके गए हैं।" else "Study flashcards and polls are paused by your school administrator."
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
                                            text = if (isRight) {
                                                if (isHindi) "सही उत्तर!" else "Great answer!"
                                            } else {
                                                if (isHindi) "विकल्प ${res.correctOptionIdx + 1} चिह्नित है" else "Option ${res.correctOptionIdx + 1} is highlighted"
                                            },
                                            tone = if (isRight) StatusTone.SUCCESS else StatusTone.INFO
                                        )
                                    }
                                } else {
                                    SecondaryButton(
                                        text = if (isDone) {
                                            if (isHindi) "पढ़ लिया ✓" else "Reviewed ✓"
                                        } else {
                                            if (isHindi) "पढ़ लिया चिह्नित करें" else "Mark Reviewed"
                                        },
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
