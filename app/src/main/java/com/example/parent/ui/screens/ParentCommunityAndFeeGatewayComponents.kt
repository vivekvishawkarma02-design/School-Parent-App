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
import androidx.compose.material.icons.rounded.Share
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
import com.example.parent.model.i18n.parentUiStr
import com.example.parent.model.i18n.parentUiFmt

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
    val childName = summary?.let { parentUiStr(isHindi, it.child.nameHi, it.child.nameEn) }
        ?: parentUiStr(isHindi, "छात्र", "Student")
    val cls = summary?.child?.className?.ifBlank { parentUiStr(isHindi, "कक्षा", "Class") }
        ?: parentUiStr(isHindi, "कक्षा", "Class")
    val attPct = summary?.attendanceSummary?.percentage ?: 0
    val dueText = summary?.feesSummary?.effectiveDuePaise?.let { ParentDisplayFormatters.formatRupeesFromPaise(it) } ?: "₹0"

    return when {
        q.isBlank() -> parentUiFmt(isHindi, "{0} ({1}) की उपस्थिति, फ़ीस, होमवर्क या परीक्षा के बारे में पूछें।", "Ask about {0} ({1}): attendance, pending fees, study tips, or offline mode.", childName, cls)
        listOf("fee", "due", "pay", "upi", "फ़ीस", "फीस", "शुल्क", "ફી", "ফি", "বকেয়া", "கட்டணம்", "ఫీజు", "ಶುಲ್ಕ", "ഫീസ്", "ਫ਼ੀਸ", "ଫିସ୍", "মাচুল", "فیس").any { q.contains(it) } -> parentUiFmt(isHindi, "{0} की शेष फ़ीस: {1}। UPI रसीद और भुगतान प्रमाण भेजने के लिए फ़ीस → डिजिटल पे खोलें।", "{0} pending fee due: {1}. Use Fees -> Digital Pay & Receipt Preview to open UPI or send UTR proof.", childName, dueText)
        listOf("attend", "present", "उपस्थिति", "हजेरी", "હાજરી", "উপস্থিতি", "வருகை", "హాజరు", "ಹಾಜರಾತಿ", "ഹാജർ", "ਹਾਜ਼ਰੀ", "ଉପସ୍ଥିତି", "حاضری").any { q.contains(it) } -> parentUiFmt(isHindi, "{2} में {0} की वर्तमान उपस्थिति {1}% है।", "{0} current attendance rate is {1}% across {2}.", childName, attPct, cls)
        listOf("video", "call", "ptm", "बैठक", "वीडियो", "कॉल", "ভিডিও", "কল", "व्हिडिओ", "વિડિયો", "வீடியோ", "వీడియో", "ವೀಡಿಯೋ", "വീഡിയോ", "ਵੀਡੀਓ", "ଭିଡିଓ", "ভিডিঅ", "ویڈیو").any { q.contains(it) } -> parentUiStr(isHindi, "अभिभावक PTM वीडियो रूम स्कूल व्यवस्थापक द्वारा नियंत्रित होते हैं और सुरक्षित HTTPS लिंक से खुलते हैं।", "Parent PTM video rooms are controlled by your school admin and launch safely via encrypted HTTPS room links.")
        listOf("homework", "diary", "test", "study", "होमवर्क", "गृहपाठ", "ગૃહકાર્ય", "হোমওয়ার্ক", "পড়াশোনা", "வீட்டுப்பாடம்", "హోంవర్క్", "ಮನೆಕೆಲಸ", "ഹോംവർക്ക്", "ਹੋਮਵਰਕ", "ହୋମୱାର୍କ", "গৃহকাৰ্য", "ہوم ورک").any { q.contains(it) } -> parentUiFmt(isHindi, "{0} के दैनिक रिवीज़न कार्ड और टेस्ट-सीरीज़ सारांश के लिए लर्निंग → होमवर्क व चाइल्ड विकि देखें।", "Check Learning -> Homework & Child Wiki for daily revision cards and batch test-series summaries for {0}.", cls)
        else -> parentUiFmt(isHindi, "{0} ({1}): उपस्थिति {2}%, शेष फ़ीस {3}। फ़ीस, उपस्थिति, PTM वीडियो या पढ़ाई टिप्स के बारे में पूछें!", "{0} ({1}): Attendance {2}%, Due Fees {3}. Ask specifically about fees, attendance, PTM video, or study tips!", childName, cls, attPct, dueText)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FeesMultiTemplateAndGatewayCard(
    feesSummary: FeesSummary,
    isHindi: Boolean,
    gatewayEnabled: Boolean = false,
    orgId: String = "",
    childName: String = "",
    schoolName: String = "",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var style by remember {
        mutableStateOf(ParentFeeCardStyle.fromWire(ParentSuiteLocalPrefs.getFeeCardTemplate(context)))
    }
    var showStylePicker by remember { mutableStateOf(false) }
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
                    text = parentUiStr(isHindi, "फ़ीस कार्ड स्टाइल व ऑनलाइन पे", "Fee Card Templates & Online Pay"),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    softWrap = true,
                    overflow = TextOverflow.Ellipsis
                )
            }
            DesignStatusChip(
                text = parentUiStr(isHindi, style.labelHi, style.labelEn),
                tone = StatusTone.INFO
            )
        }

        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))

        SecondaryButton(
            text = if (showStylePicker) {
                parentUiStr(isHindi, "स्टाइल विकल्प छिपाएं", "Hide Slip Styles")
            } else {
                parentUiStr(isHindi, "स्लिप स्टाइल बदलें", "Change Slip Style")
            },
            onClick = { showStylePicker = !showStylePicker },
            modifier = Modifier.fillMaxWidth(),
            testTag = "parent_fees_style_toggle_button"
        )

        if (showStylePicker) {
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
                        label = {
                            Text(
                                text = parentUiStr(isHindi, tpl.labelHi, tpl.labelEn),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                }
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
                        text = parentUiFmt(
                            isHindi,
                            "{0} · रसीद प्रारूप",
                            "{0} · Live Slip Layout",
                            parentUiStr(isHindi, style.labelHi, style.labelEn)
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = DesignTokens.Spacing.xs)
                    )
                    DesignStatusChip(
                        text = if (duePaise > 0L) {
                            parentUiStr(isHindi, "UPI चेकआउट उपलब्ध", "UPI Ready")
                        } else {
                            parentUiStr(isHindi, "पूर्ण भुगतान", "100% Paid")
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
                        text = "${parentUiStr(isHindi, "जमा", "Paid")}: ${ParentDisplayFormatters.formatRupeesFromPaise(paidPaise)}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${parentUiStr(isHindi, "शेष", "Due")}: ${ParentDisplayFormatters.formatRupeesFromPaise(duePaise)}",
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
                        ParentFeeCardStyle.CLASSIC -> parentUiFmt(isHindi, "पारंपरिक डबल-बॉर्डर लेज़र रसीद ({0}% पूर्ण)", "Traditional ledger slip with formal header ({0}% cleared)", paidPct)
                        ParentFeeCardStyle.MODERN -> parentUiFmt(isHindi, "कार्ड बैज और प्रगति मीटर स्टाइल ({0}% पूर्ण)", "Rounded highlight card with live progress ({0}% cleared)", paidPct)
                        ParentFeeCardStyle.MINIMAL -> parentUiFmt(isHindi, "साफ़ और हल्की एक-लाइन तालिका ({0}% पूर्ण)", "Crisp minimalist hairline summary ({0}% cleared)", paidPct)
                        ParentFeeCardStyle.DIGITAL_QR -> parentUiFmt(isHindi, "त्वरित UPI भुगतान व डिजिटल संदर्भ पट्टी ({0}% पूर्ण)", "Digital UPI reference slip & instant checkout ({0}% cleared)", paidPct)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))

        SecondaryButton(
            text = if (!gatewayEnabled) {
                parentUiStr(isHindi, "ऑनलाइन गेटवे स्कूल द्वारा नियंत्रित", "Online Pay Restricted by Owner")
            } else parentUiStr(isHindi, "ऑनलाइन फ़ीस QR व रसीद देखें", "UPI Checkout & Receipt Preview"),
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
        val studentLabel = childName.ifBlank { parentUiStr(isHindi, "छात्र", "Student") }
        val upiUriString = remember(upiVpaInput, dueRupees, previewRef, schoolName) {
            com.example.parent.model.ParentAnalyticsAndFocusEngine.buildUpiPaymentUriString(
                upiVpa = upiVpaInput,
                payeeName = schoolName.ifBlank { "School Fee Desk" },
                amountRupees = dueRupees,
                transactionNote = "Fee $previewRef"
            )
        }
        FormModalSheet(
            title = parentUiStr(isHindi, "स्कूल ऑनलाइन भुगतान डेस्क", "Online Payment & Receipt Preview"),
            subtitle = parentUiStr(isHindi, "स्कूल द्वारा अनुमोदित UPI रसीद", "Owner-controlled UPI checkout flow"),
            onDismissRequest = { showPaySheet = false },
            actions = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
                ) {
                    if (upiUriString != null) {
                        PrimaryButton(
                            text = parentUiFmt(isHindi, "UPI ऐप खोलें (₹{0})", "Open UPI App (₹{0})", dueRupees),
                            icon = Icons.Rounded.Payments,
                            onClick = {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(upiUriString))
                                runCatching { payContext.startActivity(Intent.createChooser(intent, null)) }
                                    .onFailure {
                                        proofStatus = StatusTone.WARNING to parentUiStr(isHindi, "कोई UPI ऐप उपलब्ध नहीं है।", "No UPI app available on this device.")
                                    }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (orgId.isNotBlank() && dueRupees > 0) {
                        val cleanUtrPreview = utrInput.trim().take(40)
                        val shareReceiptBody = com.example.parent.util.ParentShareExport.formatFeeNoticeBody(
                            childName = studentLabel,
                            refCode = previewRef,
                            amountRupees = dueRupees,
                            utr = cleanUtrPreview,
                            isHindi = isHindi,
                        )
                        StatusMessageBox(
                            tone = StatusTone.WARNING,
                            message = parentUiStr(
                                isHindi,
                                "गोपनीयता सूचना: नीचे 'स्कूल डेस्क' पर भेजने से यह साझा चैनल में जा सकता है। निजी तौर पर भेजने के लिए 'निजी साझा करें' चुनें।",
                                "Privacy notice: Posting to the shared Parent Desk channel may be visible to other members. Prefer 'Share Privately with Office' to send your UTR privately."
                            )
                        )
                        SecondaryButton(
                            text = parentUiStr(isHindi, "स्कूल ऑफिस से निजी साझा करें", "Share Privately with Office"),
                            icon = Icons.Rounded.Share,
                            enabled = cleanUtrPreview.length >= 4,
                            onClick = {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "Fee Payment Notice $previewRef")
                                    putExtra(Intent.EXTRA_TEXT, shareReceiptBody)
                                }
                                runCatching { payContext.startActivity(Intent.createChooser(shareIntent, null)) }
                                    .onFailure {
                                        proofStatus = StatusTone.WARNING to parentUiStr(isHindi, "शेयर करने के लिए कोई ऐप उपलब्ध नहीं है।", "No share app available on this device.")
                                    }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        SecondaryButton(
                            text = if (isSubmittingProof) {
                                parentUiStr(isHindi, "भेजा जा रहा है...", "Submitting...")
                            } else parentUiStr(isHindi, "स्कूल डेस्क चैनल पर सूचना भेजें", "Post Fee Ref to Shared Desk"),
                            icon = Icons.AutoMirrored.Rounded.Send,
                            enabled = !isSubmittingProof && cleanUtrPreview.length >= 4,
                            onClick = {
                                // Deliberately NO leading '[' so Main SuiteErpInsightsEngine.matchPaymentIntentsToStudents matches it.
                                isSubmittingProof = true
                                proofStatus = null
                                payScope.launch {
                                    ParentSuiteCloudSync.publishCommunityPost(
                                        context = payContext,
                                        orgId = orgId,
                                        schoolName = schoolName,
                                        classTag = "Fee Proof",
                                        authorName = "$studentLabel Parent",
                                        body = shareReceiptBody,
                                        isCrossSchool = false,
                                        wireChannelOverride = "parents"
                                    ).onSuccess {
                                        proofStatus = StatusTone.SUCCESS to parentUiFmt(isHindi, "यह केवल स्कूल को सूचना है ({0}); भुगतान की पुष्टि स्कूल करेगा।", "Notice sent to school ({0}). This is only a notice; payment confirmation is done by the school.", previewRef)
                                        utrInput = ""
                                    }.onFailure { err ->
                                        val reason = err.message ?: parentUiStr(isHindi, "ऑफ़लाइन", "Offline")
                                        proofStatus = StatusTone.WARNING to parentUiFmt(
                                            isHindi,
                                            "भेजा नहीं जा सका: {0}",
                                            "Could not send proof: {0}",
                                            reason
                                        )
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
                        text = parentUiStr(isHindi, "ठीक है", "Close"),
                        onClick = { showPaySheet = false },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        ) {
            StatusMessageBox(
                tone = StatusTone.INFO,
                message = parentUiFmt(isHindi, "देय राशि: {0}। यह केवल स्कूल को सूचना भेजने की सुविधा है; भुगतान की पुष्टि स्कूल करेगा ({1})।", "Payable amount: {0}. Enter the school's official UPI ID to open your UPI app. This is only a notice to the school; payment confirmation is done by the school ({1}).", ParentDisplayFormatters.formatRupeesFromPaise(feesSummary.effectiveDuePaise), previewRef)
            )
            Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
            FormField(
                value = upiVpaInput,
                onValueChange = { upiVpaInput = it.trim().take(64) },
                label = parentUiStr(isHindi, "स्कूल UPI आईडी (उदा. school@upi)", "School UPI ID (e.g. school@upi)"),
                singleLine = true
            )
            if (orgId.isNotBlank() && dueRupees > 0) {
                Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
                FormField(
                    value = utrInput,
                    onValueChange = { utrInput = it.trim().take(40) },
                    label = parentUiStr(isHindi, "UTR / लेनदेन संख्या (भुगतान के बाद)", "UTR / Reference No. (after paying)"),
                    singleLine = true
                )
            }
            proofStatus?.let { (tone, msg) ->
                Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
                StatusMessageBox(tone = tone, message = msg, testTag = "parent_fee_proof_status")
            }
            Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
            DesignKeyValueRow(
                label = parentUiStr(isHindi, "संदर्भ कोड", "Preview Ref"),
                value = previewRef,
                valueFontWeight = FontWeight.Bold
            )
            DesignKeyValueRow(
                label = parentUiStr(isHindi, "गेटवे स्थिति", "Gateway Status"),
                value = when {
                    dueRupees <= 0 -> parentUiStr(isHindi, "कोई बकाया नहीं", "No Dues Pending")
                    upiUriString != null -> parentUiStr(isHindi, "तैयार — पुष्टि स्कूल करेगा", "Ready — Confirmed by School Only")
                    else -> parentUiStr(isHindi, "स्कूल UPI आईडी दर्ज करें", "Enter School UPI ID")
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
    val schoolLabel = summary?.let { parentUiStr(isHindi, it.child.schoolLabelHi, it.child.schoolLabelEn) }.orEmpty()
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
                    title = parentUiStr(isHindi, "दैनिक 5-मिनट सक्रिय रिवीज़न", "Daily 5-Minute Active Recall"),
                    subjectOrRoute = classTag,
                    body = parentUiStr(isHindi, "कॉपी खोलने से पहले बच्चे से आज के पसंदीदा पाठ के 3 मुख्य बिंदु पूछें।", "Have your child summarize today's favorite lesson in 3 clear points before opening notebooks.")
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
    var isPosting by remember { mutableStateOf(false) }
    var likingPostId by remember { mutableStateOf<String?>(null) }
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
                postFeedback = StatusTone.WARNING to parentUiStr(isHindi, "क्लाउड अपडेट अभी उपलब्ध नहीं — स्थानीय डेटा दिख रहा है।", "Cloud sync unavailable — showing cached data.")
            }
        }
    }

    FormModalSheet(
        title = parentUiStr(isHindi, "अभिभावक कम्युनिटी, AI व वीडियो PTM", "Community Groups, AI Helper & PTM Video"),
        subtitle = summary?.let { "${it.child.displayName(isHindi)} · ${it.child.className}" },
        onDismissRequest = onDismiss,
        testTag = "parent_community_ai_sheet",
        actions = {
            PrimaryButton(
                text = parentUiStr(isHindi, "बंद करें", "Done"),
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
            add(0 to parentUiStr(isHindi, "समूह चैट", "Class Chat"))
            if (policy.allowParentAiHelper) {
                add(1 to parentUiStr(isHindi, "AI सहायक", "Parent AI"))
            }
            add(2 to parentUiStr(isHindi, "वीडियो व कॉल", "Video & Calls"))
            add(3 to parentUiStr(isHindi, "स्टडी हब", "Study Hub"))
        }
        LaunchedEffect(visibleTabs) {
            if (visibleTabs.none { it.first == activeTab }) {
                activeTab = 0
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
        ) {
            visibleTabs.forEach { (tabId, label) ->
                FilterChip(
                    selected = activeTab == tabId,
                    onClick = { activeTab = tabId },
                    label = { Text(label, maxLines = 2, overflow = TextOverflow.Ellipsis) },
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
                        message = parentUiStr(isHindi, "स्कूल प्रमुख द्वारा कम्युनिटी चैनल अस्थायी रूप से सीमित हैं।", "Community channels are currently restricted by the School Owner.")
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                        verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
                    ) {
                        listOf(
                            "Class Group" to (parentUiStr(isHindi, "कक्षा समूह", "Class Group")),
                            "Feedback & Leave" to (parentUiStr(isHindi, "फ़ीडबैक व अवकाश", "Feedback & Leave")),
                            "School Notice" to (parentUiStr(isHindi, "स्कूल सूचना", "School Notice")),
                            "Transport Alert" to (parentUiStr(isHindi, "बस अलर्ट", "Transport Alert")),
                            "Cross-School Forum" to (parentUiStr(isHindi, "साझा फ़ोरम", "Cross-School Forum"))
                        ).forEach { (chWire, chLabel) ->
                            if (chWire == "Cross-School Forum" && !policy.allowCrossSchoolNetwork) return@forEach
                            FilterChip(
                                selected = selectedChannel == chWire,
                                onClick = { selectedChannel = chWire },
                                label = { Text(chLabel, maxLines = 2, overflow = TextOverflow.Ellipsis) },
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
                                label = { Text(parentUiStr(isHindi, "सभी विषय", "All Topics"), maxLines = 2, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            )
                            PARENT_SOCIAL_HASHTAGS.forEach { tag ->
                                FilterChip(
                                    selected = selectedHashtag == tag,
                                    onClick = { selectedHashtag = if (selectedHashtag == tag) null else tag },
                                    label = { Text(tag, maxLines = 2, overflow = TextOverflow.Ellipsis) },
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
                                                    contentDescription = parentUiFmt(isHindi, "{0} को उत्तर दें", "Reply to {0}", post.authorAlias)
                                                )
                                            }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                enabled = likingPostId != post.id,
                                                onClick = {
                                                    if (likingPostId == post.id) return@IconButton
                                                    likingPostId = post.id
                                                    val next = posts.map { if (it.id == post.id) it.copy(likes = it.likes + 1) else it }
                                                    posts = next
                                                    ParentSuiteLocalPrefs.saveCommunityPostsJson(context, ParentFeedbackAndLeaveEngine.encodePostsJson(next), orgId)
                                                    coroutineScope.launch {
                                                        try {
                                                            runCatching {
                                                                ParentSuiteCloudSync.likeCommunityPost(
                                                                    context = context,
                                                                    orgId = orgId,
                                                                    postId = post.id,
                                                                    isCrossSchool = post.channel == "Cross-School Forum"
                                                                )
                                                            }.onFailure {
                                                                postFeedback = StatusTone.WARNING to parentUiStr(isHindi, "लाइक सिंक नहीं हो सका।", "Could not sync like.")
                                                            }
                                                        } finally {
                                                            likingPostId = null
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.minimumInteractiveComponentSize()
                                            ) {
                                                Icon(
                                                    Icons.Rounded.ThumbUp,
                                                    contentDescription = parentUiFmt(isHindi, "पसंद करें ({0})", "Like post ({0})", post.likes)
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
                                message = parentUiStr(isHindi, "साझा नेटवर्क फ़ोरम अभिभावकों के लिए केवल पढ़ने योग्य है। प्रश्न भेजने के लिए 'कक्षा समूह' या 'फ़ीडबैक व अवकाश' चुनें।", "Cross-School Forum is read-only for parent accounts. Use Class Group or Feedback & Leave to post.")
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
                                        label = { Text(tag, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    )
                                }
                            }
                            FormField(
                                value = draftText,
                                onValueChange = { draftText = it.take(200) },
                                label = parentUiStr(isHindi, "नया संदेश या प्रश्न लिखें", "Ask a class question or post"),
                                helperText = "${draftText.length}/200",
                                singleLine = false
                            )
                            Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
                            PrimaryButton(
                                text = parentUiStr(isHindi, "पोस्ट करें", "Post to Group"),
                                icon = Icons.AutoMirrored.Rounded.Send,
                                enabled = draftText.isNotBlank() && !isPosting,
                                onClick = {
                                    if (draftText.isNotBlank() && !isPosting) {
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
                                            isPosting = true
                                            coroutineScope.launch {
                                                try {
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
                                                        postFeedback = StatusTone.SUCCESS to parentUiStr(isHindi, "संदेश समूह में साझा किया गया।", "Posted to class group.")
                                                    }.onFailure { err ->
                                                        val reason = err.message ?: parentUiStr(isHindi, "ऑफ़लाइन", "Offline")
                                                        postFeedback = StatusTone.WARNING to parentUiFmt(
                                                            isHindi,
                                                            "संदेश भेजा नहीं जा सका: {0}",
                                                            "Could not post: {0}",
                                                            reason
                                                        )
                                                    }
                                                } finally {
                                                    isPosting = false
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
                                message = parentUiStr(isHindi, "इस चैनल पर अभी कोई लाइव अपडेट नहीं है।", "No live updates posted in this channel yet.")
                            )
                        }
                    }
                }
            }

            1 -> {
                FormField(
                    value = aiInput,
                    onValueChange = { aiInput = it.take(160) },
                    label = parentUiStr(isHindi, "AI सहायक से पूछें", "Ask Parent AI (fees, attendance, study tip)"),
                    singleLine = false
                )
                Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
                PrimaryButton(
                    text = parentUiStr(isHindi, "उत्तर देखें", "Ask Assistant"),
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
                        message = parentUiStr(isHindi, "वीडियो PTM रूम अभी स्कूल प्रमुख द्वारा अस्थायी रूप से बंद हैं।", "Video PTM rooms are currently paused by the School Owner.")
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
                                            text = parentUiFmt(isHindi, "होस्ट: {0} · कोड: {1}", "Host: {0} · Code: {1}", room.createdByName, room.roomCode),
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 2,
                                            softWrap = true,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .align(Alignment.CenterVertically)
                                                .padding(end = DesignTokens.Spacing.xs)
                                        )
                                        SecondaryButton(
                                            text = parentUiStr(isHindi, "जुड़ें", "Join"),
                                            onClick = {
                                                val safeUri = ParentSuiteCloudSync.resolveLaunchUriString(room.topic, room.joinUrl)
                                                val ok = safeUri.isNotBlank() && runCatching {
                                                    context.startActivity(
                                                        Intent(Intent.ACTION_VIEW, android.net.Uri.parse(safeUri))
                                                    )
                                                }.isSuccess
                                                if (!ok) {
                                                    postFeedback = StatusTone.WARNING to parentUiStr(isHindi, "सुरक्षित लिंक खोलने के लिए कोई ऐप नहीं मिला।", "Invalid link or no app available to open meeting.")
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
                            message = parentUiStr(isHindi, "अभी स्कूल प्रमुख द्वारा कोई सक्रिय वीडियो PTM रूम नहीं खोला गया है। रूम शुरू होने पर यहाँ दिखेगा।", "No active school-hosted PTM video room right now. Rooms appear here once started by your school.")
                        )
                    }
                }
            }

            else -> {
                if (!policy.studyToolsEnabled) {
                    StatusMessageBox(
                        tone = StatusTone.WARNING,
                        message = parentUiStr(isHindi, "अध्ययन फ़्लैशकार्ड व पोल अभी स्कूल व्यवस्थापक द्वारा रोके गए हैं।", "Study flashcards and polls are paused by your school administrator.")
                    )
                } else {
                    Text(
                        text = parentUiFmt(isHindi, "स्कूल द्वारा साझा किए गए फ्लैशकार्ड, क्विज़ और पोल ({0} पूर्ण):", "Teacher-shared Study Flashcards, Quizzes & Polls ({0} done):", completedStudyIds.size),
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
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = parentUiStr(isHindi, "पूर्ण", "Completed"),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Text(text = res.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(text = res.body, style = MaterialTheme.typography.bodySmall)
                                if (res.quizOptions.isNotEmpty()) {
                                    val picked = selectedQuizAnswers[res.id]
                                    res.quizOptions.forEachIndexed { idx, opt ->
                                        val markQuizOption: () -> Unit = {
                                            selectedQuizAnswers[res.id] = idx
                                            if (res.correctOptionIdx < 0 || idx == res.correctOptionIdx) {
                                                ParentSuiteLocalPrefs.markStudyResourceCompleted(context, res.id)
                                                completedStudyIds = ParentSuiteLocalPrefs.getCompletedStudyResourceIds(context)
                                            }
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable(onClick = markQuizOption),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            RadioButton(
                                                selected = picked == idx,
                                                onClick = markQuizOption
                                            )
                                            Text(text = opt, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                    if (picked != null && res.correctOptionIdx >= 0) {
                                        val isRight = picked == res.correctOptionIdx
                                        DesignStatusChip(
                                            text = if (isRight) {
                                                parentUiStr(isHindi, "सही उत्तर!", "Great answer!")
                                            } else {
                                                parentUiFmt(isHindi, "विकल्प {0} चिह्नित है", "Option {0} is highlighted", res.correctOptionIdx + 1)
                                            },
                                            tone = if (isRight) StatusTone.SUCCESS else StatusTone.INFO
                                        )
                                    }
                                } else {
                                    SecondaryButton(
                                        text = if (isDone) {
                                            parentUiStr(isHindi, "पढ़ लिया ✓", "Reviewed ✓")
                                        } else {
                                            parentUiStr(isHindi, "पढ़ लिया चिह्नित करें", "Mark Reviewed")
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
