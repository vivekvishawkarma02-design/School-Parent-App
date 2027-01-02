package com.example.parent.ui.screens

import android.content.ClipData
import com.example.parent.BuildConfig
import com.example.parent.ui.components.ParentSlideChatDrawerOverlay
import com.example.parent.voice.ParentPromptRouter
import com.example.parent.voice.ParentIntent
import com.example.parent.voice.VoiceChatPanel
import com.example.parent.voice.VoiceDrawerButton
import com.example.parent.voice.VoiceText
import com.example.parent.voice.voiceCode
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.parent.auth.AuthUser
import com.example.parent.data.ParentAiChatMessage
import com.example.parent.data.ParentSuiteLocalPrefs
import com.example.parent.model.ChildSummary
import com.example.parent.model.i18n.parentUiStr
import com.example.parent.ui.design.AppTopBar
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.FormField
import com.example.parent.ui.design.InfoCard
import com.example.parent.ui.design.SecondaryButton
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParentAiHelperScreen(
    user: AuthUser?,
    summary: ChildSummary?,
    isHindi: Boolean,
    onBack: () -> Unit,
    onOpenMessenger: () -> Unit = {},
    onOpenFees: () -> Unit = {},
    onOpenBusTracking: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val uid = user?.uid?.ifBlank { "local" } ?: "local"
    var messages by remember(uid) { mutableStateOf(ParentSuiteLocalPrefs.loadAiChatHistory(context, uid)) }
    var prompt by remember { mutableStateOf("") }

    val code = voiceCode(isHindi)
    var drawer by remember(uid, summary?.child) { mutableStateOf(false) }
    var tutor by remember(uid) { mutableStateOf(false) }

    fun submit(raw: String) {
        val clean = raw.trim()
        if (clean.isBlank()) return
        val now = System.currentTimeMillis()
        val uMsg = ParentAiChatMessage(UUID.randomUUID().toString().take(8), true,
            if (BuildConfig.OFFLINE_ASSISTANT && ParentPromptRouter.classify(clean) == ParentIntent.GATE)
                clean.replace(Regex("[0-9]{4,}"), "••••") else clean, now)
        val reply = if (BuildConfig.OFFLINE_ASSISTANT) {
            ParentPromptRouter.answer(clean, tutor, code, isHindi, summary?.feesSummary?.policyNote.orEmpty()) {
                answerParentAiQuery(clean, summary, isHindi)
            }
        } else answerParentAiQuery(clean, summary, isHindi)
        val aMsg = ParentAiChatMessage(UUID.randomUUID().toString().take(8), false, reply, now + 1)
        val next = (messages + uMsg + aMsg).takeLast(50)
        messages = next
        ParentSuiteLocalPrefs.saveAiChatHistory(context, uid, next)
        prompt = ""
    }

    val ideas = listOf(
        parentUiStr(isHindi, "उपस्थिति का सारांश", "Attendance summary"),
        parentUiStr(isHindi, "शेष फ़ीस व UPI", "Pending fees & UPI"),
        parentUiStr(isHindi, "होमवर्क व पढ़ाई", "Homework & study tips"),
        parentUiStr(isHindi, "वीडियो PTM व कॉल", "PTM video calls"),
    )

    androidx.compose.foundation.layout.Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().imePadding().testTag("parent_ai_helper_screen")) {
            AppTopBar(
                title = parentUiStr(isHindi, "AI सहायक", "AI Helper"),
                subtitle = parentUiStr(isHindi, "आपकी संतान के डेटा से सहायता", "On-device parent assistant"),
                onBackClick = onBack,
            )
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = DesignTokens.Spacing.screenMargin),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 12.dp),
            ) {
                if (messages.isEmpty()) {
                    item {
                        InfoCard {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Box(Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    }
                                    Text(parentUiStr(isHindi, "मैं आपकी क्या सहायता करूँ?", "How can I help today?"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    ideas.forEach { idea ->
                                        FilterChip(selected = false, onClick = { submit(idea) }, label = { Text(idea) }, leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(16.dp)) })
                                    }
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SecondaryButton(text = parentUiStr(isHindi, "मैसेंजर खोलें", "Open Messenger"), onClick = onOpenMessenger)
                                    SecondaryButton(text = parentUiStr(isHindi, "फ़ीस देखें", "View Fees"), onClick = onOpenFees)
                                    SecondaryButton(text = parentUiStr(isHindi, "बस ट्रैकिंग", "Bus Tracking"), onClick = onOpenBusTracking)
                                }
                            }
                        }
                    }
                } else {
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            SecondaryButton(
                                text = parentUiStr(isHindi, "नई चैट", "New Chat"),
                                icon = Icons.Rounded.DeleteOutline,
                                onClick = {
                                    messages = emptyList()
                                    ParentSuiteLocalPrefs.saveAiChatHistory(context, uid, emptyList())
                                },
                            )
                        }
                    }
                    items(messages, key = { it.id }) { msg ->
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = if (msg.isUser) Alignment.End else Alignment.Start) {
                            Surface(
                                color = if (msg.isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = RoundedCornerShape(DesignTokens.Radius.card),
                                modifier = Modifier.widthIn(max = 300.dp),
                            ) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(msg.text, style = MaterialTheme.typography.bodyMedium)
                                    if (!msg.isUser) {
                                        FilterChip(
                                            selected = false,
                                            onClick = {
                                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                cm?.setPrimaryClip(ClipData.newPlainText("AI Reply", msg.text))
                                            },
                                            label = { Text(parentUiStr(isHindi, "कॉपी", "Copy")) },
                                            leadingIcon = { Icon(Icons.Rounded.ContentCopy, null, Modifier.size(14.dp)) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FormField(value = prompt, onValueChange = { prompt = it.take(400) }, label = parentUiStr(isHindi, "उपस्थिति, फ़ीस या पढ़ाई पूछें…", "Ask about attendance, fees or study…"), singleLine = false, modifier = Modifier.weight(1f))
                    VoiceDrawerButton(isHindi) { drawer = true }
                    IconButton(onClick = { submit(prompt) }, modifier = Modifier.testTag("parent_ai_send_btn")) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = parentUiStr(isHindi, "पूछें", "Send"), tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        if (BuildConfig.OFFLINE_ASSISTANT) {
            ParentSlideChatDrawerOverlay(drawer, VoiceText.drawer(code), isHindi, { drawer = false }) {
                VoiceChatPanel(
                    hi = isHindi, draft = prompt, onDraft = { prompt = it },
                    response = messages.lastOrNull { !it.isUser }?.text.orEmpty(), send = { submit(prompt) }
                ) {
                    FilterChip(
                        selected = tutor,
                        onClick = { tutor = !tutor },
                        label = { Text(ParentPromptRouter.tutor(code)) }
                    )
                }
            }
        }
    }
}
