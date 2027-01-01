package com.example.parent.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.VideoCall
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.parent.auth.AuthUser
import com.example.parent.data.ParentCustomConversation
import com.example.parent.data.ParentSuiteCloudSync
import com.example.parent.data.ParentSuiteLocalPrefs
import com.example.parent.data.ParentVideoRoomItem
import com.example.parent.model.ChildSummary
import com.example.parent.model.ParentCommunityPostItem
import com.example.parent.model.i18n.parentUiFmt
import com.example.parent.model.i18n.parentUiStr
import com.example.parent.ui.design.AppTopBar
import com.example.parent.ui.design.DesignStatusChip
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.FormField
import com.example.parent.ui.design.InfoCard
import com.example.parent.ui.design.PrimaryButton
import com.example.parent.ui.design.SecondaryButton
import com.example.parent.ui.theme.StatusMessageBox
import com.example.parent.ui.theme.StatusTone
import com.example.parent.ui.theme.rememberScrollBottomPadding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private val PARENT_QUICK_EMOJIS = listOf("👍", "❤️", "🙏", "👏", "😊", "✅", "📚", "❓")

private data class ParentConvUiItem(
    val id: String,
    val isChannel: Boolean,
    val title: String,
    val description: String,
    val wireChannel: String,
    val groupTag: String,
    val isCustom: Boolean = false,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParentMessengerScreen(
    user: AuthUser?,
    summary: ChildSummary?,
    isHindi: Boolean,
    isOffline: Boolean,
    onBack: () -> Unit,
    onOpenUserProfile: () -> Unit,
    onOpenAiHelper: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val orgId = summary?.child?.orgId.orEmpty()
    val schoolName = summary?.child?.displaySchool(isHindi).orEmpty().ifBlank { "Campus" }
    val classTag = summary?.child?.className?.ifBlank { "General" } ?: "General"
    val uid = user?.uid?.ifBlank { "local" } ?: "local"

    val savedProfile = remember(uid) { ParentSuiteLocalPrefs.loadUserProfile(context, uid) }
    val authorName = remember(savedProfile, user) {
        savedProfile.displayName.ifBlank { user?.displayName?.ifBlank { null } ?: "Parent" }
    }
    val avatarBitmap = remember(savedProfile.photoBase64) {
        decodeParentPhoto(savedProfile.photoBase64)
    }

    var posts by remember(orgId) { mutableStateOf(loadCachedParentPosts(context, orgId)) }
    var videoRooms by remember(orgId) { mutableStateOf<List<ParentVideoRoomItem>>(emptyList()) }
    var customConvs by remember(orgId) { mutableStateOf(ParentSuiteLocalPrefs.loadCustomConversations(context, orgId)) }
    var pinnedIds by remember(orgId) { mutableStateOf(ParentSuiteLocalPrefs.loadPinnedPostIds(context, orgId)) }
    var isSyncing by remember { mutableStateOf(false) }
    var syncNonce by remember { mutableIntStateOf(0) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    var mainTab by remember { mutableIntStateOf(0) } // 0=Chats, 1=Calls/Live, 2=Profile
    var filterMode by remember { mutableIntStateOf(0) } // 0=All, 1=Groups, 2=Channels
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var activeConv by remember { mutableStateOf<ParentConvUiItem?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showFeedbackDesk by remember { mutableStateOf(false) }

    // Pre-join Zoom-style options
    var joinMicMuted by remember { mutableStateOf(true) }
    var joinVideoMuted by remember { mutableStateOf(false) }

    LaunchedEffect(orgId, isOffline, syncNonce) {
        if (orgId.isNotBlank() && !isOffline) {
            isSyncing = true
            ParentSuiteCloudSync.fetchCommunityPosts(context, orgId, includeCrossSchool = true).onSuccess { remote ->
                val mapped = remote.map { p ->
                    ParentCommunityPostItem(
                        id = p.id,
                        channel = p.channel,
                        authorAlias = p.authorName,
                        body = p.message,
                        likes = p.likesCount,
                        groupTag = p.groupTag,
                        authorRole = p.authorRole,
                        createdAtMs = p.createdAtMs,
                    )
                }
                posts = mapped
                saveCachedParentPosts(context, orgId, mapped)
            }
            ParentSuiteCloudSync.fetchVideoRooms(context, orgId).onSuccess { rooms ->
                videoRooms = rooms
            }
            isSyncing = false
        }
    }

    val builtIn = remember(isHindi, classTag) {
        listOf(
            ParentConvUiItem("campus", true, parentUiStr(isHindi, "कैंपस घोषणाएँ", "Campus Announcements"), parentUiStr(isHindi, "स्कूल सूचनाएँ व मुख्य अपडेट", "Official school notices & updates"), "campus", "General"),
            ParentConvUiItem("class_grp", false, parentUiFmt(isHindi, "कक्षा {0} ग्रुप", "Class {0} Group", classTag), parentUiStr(isHindi, "क्लास चर्चा व लाइव क्लास लिंक", "Class discussions & live class invites"), "group", classTag),
            ParentConvUiItem("parent_desk", false, parentUiStr(isHindi, "अभिभावक डेस्क", "Parent Desk"), parentUiStr(isHindi, "स्कूल कार्यालय से सीधा संवाद", "Direct messages with school office"), "parents", "DM:AllParents"),
            ParentConvUiItem("transport", true, parentUiStr(isHindi, "परिवहन अपडेट", "Transport Dispatch"), parentUiStr(isHindi, "बस रूट अलर्ट व समय बदलाव", "Bus route alerts & timing updates"), "transport", "DM:Drivers"),
            ParentConvUiItem("network", true, parentUiStr(isHindi, "अंतर-विद्यालय फ़ोरम", "Inter-School Forum"), parentUiStr(isHindi, "समुदाय व शैक्षिक अपडेट", "Community learning updates"), "network", "General"),
        )
    }
    val allConvs = remember(customConvs, builtIn) {
        customConvs.map { ParentConvUiItem(it.id, it.isChannel, it.title, it.description, if (it.isChannel) "campus" else "group", it.groupTag, true) } + builtIn
    }

    fun postsFor(conv: ParentConvUiItem): List<ParentCommunityPostItem> =
        posts.filter { p ->
            when {
                conv.isCustom -> p.groupTag.equals(conv.groupTag, ignoreCase = true)
                conv.id == "class_grp" -> p.channel == "group" && !p.groupTag.startsWith("GRP:") && !p.groupTag.startsWith("CHN:")
                else -> p.channel == conv.wireChannel
            }
        }.sortedByDescending { it.createdAtMs }

    val openConv = activeConv
    if (openConv != null) {
        ParentThreadScreen(
            conv = openConv,
            messages = postsFor(openConv),
            pinnedIds = pinnedIds,
            isHindi = isHindi,
            authorName = authorName,
            onBack = { activeConv = null },
            onLike = { post ->
                val updated = posts.map { if (it.id == post.id) it.copy(likes = it.likes + 1) else it }
                posts = updated
                saveCachedParentPosts(context, orgId, updated)
                scope.launch {
                    ParentSuiteCloudSync.likeCommunityPost(context, orgId, post.id, openConv.wireChannel == "network")
                }
            },
            onTogglePin = { post ->
                val next = if (post.id in pinnedIds) pinnedIds - post.id else pinnedIds + post.id
                pinnedIds = next
                ParentSuiteLocalPrefs.savePinnedPostIds(context, orgId, next)
            },
            onSend = { body ->
                val local = ParentCommunityPostItem(
                    id = UUID.randomUUID().toString().take(8),
                    channel = openConv.wireChannel,
                    authorAlias = authorName,
                    body = body.take(700),
                    likes = 0,
                    groupTag = openConv.groupTag,
                    authorRole = "Parent",
                    createdAtMs = System.currentTimeMillis(),
                )
                val updated = listOf(local) + posts
                posts = updated
                saveCachedParentPosts(context, orgId, updated)
                if (!isOffline && orgId.isNotBlank()) {
                    scope.launch {
                        ParentSuiteCloudSync.publishCommunityPost(
                            context = context,
                            orgId = orgId,
                            schoolName = schoolName,
                            classTag = openConv.groupTag,
                            authorName = authorName,
                            body = local.body,
                            isCrossSchool = openConv.wireChannel == "network",
                            wireChannelOverride = openConv.wireChannel,
                        ).onFailure {
                            statusNotice = parentUiStr(isHindi, "संदेश स्थानीय रूप से सहेजा गया।", "Saved locally; will sync online.")
                        }
                    }
                }
            },
            modifier = modifier,
        )
        return
    }

    Scaffold(
        modifier = modifier.fillMaxSize().testTag("parent_messenger_screen"),
        topBar = {
            AppTopBar(
                title = parentUiStr(isHindi, "कैंपस मैसेंजर", "Campus Messenger"),
                subtitle = parentUiFmt(isHindi, "{0} लाइव क्लास/कॉल", "{0} live rooms", videoRooms.size),
                onBackClick = onBack,
            )
        },
        floatingActionButton = {
            if (mainTab == 0) {
                FloatingActionButton(
                    onClick = { showCreateDialog = true },
                    modifier = Modifier.testTag("parent_messenger_create_fab"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = parentUiStr(isHindi, "नया ग्रुप या चैनल", "New Group or Channel"))
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = DesignTokens.Spacing.screenMargin),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = mainTab == 0, onClick = { mainTab = 0 }, label = { Text(parentUiStr(isHindi, "चैट व चैनल", "Chats")) }, leadingIcon = { Icon(Icons.Rounded.Forum, null, Modifier.size(16.dp)) })
                    FilterChip(selected = mainTab == 1, onClick = { mainTab = 1 }, label = { Text(parentUiFmt(isHindi, "कॉल ({0})", "Calls ({0})", videoRooms.size)) }, leadingIcon = { Icon(Icons.Rounded.VideoCall, null, Modifier.size(16.dp)) })
                    FilterChip(selected = mainTab == 2, onClick = { mainTab = 2 }, label = { Text(parentUiStr(isHindi, "प्रोफ़ाइल", "Profile")) }, leadingIcon = { Icon(Icons.Rounded.Person, null, Modifier.size(16.dp)) })
                }
                Row {
                    IconButton(onClick = { searchOpen = !searchOpen }) {
                        Icon(if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search, contentDescription = parentUiStr(isHindi, "खोजें", "Search"))
                    }
                    IconButton(onClick = { if (!isOffline && !isSyncing) syncNonce += 1 }, enabled = !isOffline && !isSyncing) {
                        Icon(Icons.Rounded.Sync, contentDescription = parentUiStr(isHindi, "रिफ़्रेश", "Refresh"))
                    }
                }
            }
            if (isSyncing) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            statusNotice?.let { StatusMessageBox(tone = StatusTone.INFO, message = it) }
            if (searchOpen) {
                FormField(value = searchQuery, onValueChange = { searchQuery = it.take(40) }, label = parentUiStr(isHindi, "चैट या संदेश खोजें", "Search chats or messages"))
            }

            when (mainTab) {
                0 -> {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = filterMode == 0, onClick = { filterMode = 0 }, label = { Text(parentUiStr(isHindi, "सभी", "All")) })
                        FilterChip(selected = filterMode == 1, onClick = { filterMode = 1 }, label = { Text(parentUiStr(isHindi, "ग्रुप", "Groups")) })
                        FilterChip(selected = filterMode == 2, onClick = { filterMode = 2 }, label = { Text(parentUiStr(isHindi, "चैनल", "Channels")) })
                    }
                    val q = searchQuery.trim()
                    val filtered = allConvs.filter { c ->
                        val okKind = when (filterMode) {
                            1 -> !c.isChannel
                            2 -> c.isChannel
                            else -> true
                        }
                        val okQ = q.isBlank() || c.title.contains(q, ignoreCase = true) || postsFor(c).any { it.body.contains(q, ignoreCase = true) }
                        okKind && okQ
                    }
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = rememberScrollBottomPadding() + 64.dp),
                    ) {
                        items(filtered, key = { it.id }) { conv ->
                            val msgs = postsFor(conv)
                            val latest = msgs.firstOrNull()
                            InfoCard(onClick = { activeConv = conv }, modifier = Modifier.fillMaxWidth()) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Box(
                                        modifier = Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = conv.title.take(2).uppercase(Locale.ROOT),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                    }
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(conv.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                            latest?.let { Text(formatParentTime(it.createdAtMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                                        }
                                        Text(latest?.let { "${it.authorAlias}: ${it.body}" } ?: conv.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        DesignStatusChip(text = if (conv.isChannel) parentUiStr(isHindi, "चैनल", "Channel") else parentUiStr(isHindi, "ग्रुप", "Group"), tone = if (conv.isChannel) StatusTone.INFO else StatusTone.NEUTRAL)
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = rememberScrollBottomPadding()),
                    ) {
                        item {
                            InfoCard {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(parentUiStr(isHindi, "जुड़ने से पहले मीटिंग सेटिंग", "Pre-Join Call Settings"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(parentUiStr(isHindi, "माइक बंद रखकर जुड़ें", "Join with mic muted"), style = MaterialTheme.typography.bodySmall)
                                        Switch(checked = joinMicMuted, onCheckedChange = { joinMicMuted = it })
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(parentUiStr(isHindi, "कैमरा बंद रखकर जुड़ें", "Join with camera off"), style = MaterialTheme.typography.bodySmall)
                                        Switch(checked = joinVideoMuted, onCheckedChange = { joinVideoMuted = it })
                                    }
                                }
                            }
                        }
                        if (videoRooms.isEmpty()) {
                            item {
                                StatusMessageBox(tone = StatusTone.INFO, message = parentUiStr(isHindi, "अभी स्कूल की ओर से कोई लाइव क्लास या PTM कॉल रूम सक्रिय नहीं है।", "No active live classes or PTM call rooms right now."))
                            }
                        } else {
                            items(videoRooms, key = { it.id }) { room ->
                                InfoCard {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(room.topic, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(parentUiFmt(isHindi, "रूम कोड: {0}", "Code: {0}", room.roomCode), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            PrimaryButton(
                                                text = parentUiStr(isHindi, "जुड़ें", "Join"),
                                                icon = Icons.Rounded.VideoCall,
                                                onClick = {
                                                    val flags = buildList {
                                                        if (joinMicMuted) add("config.startWithAudioMuted=true")
                                                        if (joinVideoMuted) add("config.startWithVideoMuted=true")
                                                    }
                                                    val target = if (flags.isNotEmpty() && !room.joinUrl.contains("#")) "${room.joinUrl}#${flags.joinToString("&")}" else room.joinUrl
                                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target))) }
                                                        .onFailure { statusNotice = parentUiStr(isHindi, "ब्राउज़र नहीं मिला।", "No browser available.") }
                                                },
                                            )
                                            SecondaryButton(
                                                text = parentUiStr(isHindi, "कॉपी", "Copy"),
                                                icon = Icons.Rounded.ContentCopy,
                                                onClick = {
                                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                    cm?.setPrimaryClip(ClipData.newPlainText("Call Invite", room.joinUrl))
                                                    statusNotice = parentUiStr(isHindi, "लिंक कॉपी हुआ।", "Invite link copied.")
                                                },
                                            )
                                            SecondaryButton(
                                                text = parentUiStr(isHindi, "शेयर", "Share"),
                                                icon = Icons.Rounded.Share,
                                                onClick = {
                                                    val share = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, "${room.topic}\n${room.joinUrl}") }
                                                    runCatching { context.startActivity(Intent.createChooser(share, null)) }
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = rememberScrollBottomPadding()),
                    ) {
                        item {
                            InfoCard {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        if (avatarBitmap != null) {
                                            Image(bitmap = avatarBitmap.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(56.dp).clip(CircleShape))
                                        } else {
                                            Box(Modifier.size(56.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                                                Text(authorName.take(2).uppercase(Locale.ROOT), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        Column(Modifier.weight(1f)) {
                                            Text(authorName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            Text(savedProfile.bio.ifBlank { parentUiStr(isHindi, "फ़ोटो, फ़ोन और पता जोड़ें", "Add photo, phone & address") }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(parentUiFmt(isHindi, "प्रोफ़ाइल पूर्णता: {0}%", "Profile complete: {0}%", savedProfile.completenessPercent), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                    PrimaryButton(text = parentUiStr(isHindi, "मेरी प्रोफ़ाइल संपादित करें", "Edit My Profile"), onClick = onOpenUserProfile, modifier = Modifier.fillMaxWidth())
                                    SecondaryButton(text = parentUiStr(isHindi, "अवकाश व फ़ीडबैक डेस्क", "Feedback & Leave Desk"), onClick = { showFeedbackDesk = true }, modifier = Modifier.fillMaxWidth())
                                    SecondaryButton(text = parentUiStr(isHindi, "AI सहायक खोलें", "Open AI Helper"), onClick = onOpenAiHelper, modifier = Modifier.fillMaxWidth())
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var isChannel by remember { mutableStateOf(false) }
        var title by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text(parentUiStr(isHindi, "नया ग्रुप या चैनल", "New Group or Channel")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !isChannel, onClick = { isChannel = false }, label = { Text(parentUiStr(isHindi, "ग्रुप", "Group")) }, leadingIcon = { Icon(Icons.Rounded.Groups, null, Modifier.size(16.dp)) })
                        FilterChip(selected = isChannel, onClick = { isChannel = true }, label = { Text(parentUiStr(isHindi, "चैनल", "Channel")) }, leadingIcon = { Icon(Icons.Rounded.Forum, null, Modifier.size(16.dp)) })
                    }
                    FormField(value = title, onValueChange = { title = it.take(40) }, label = parentUiStr(isHindi, "नाम", "Name"))
                    FormField(value = desc, onValueChange = { desc = it.take(120) }, label = parentUiStr(isHindi, "विवरण", "Description"))
                }
            },
            confirmButton = {
                TextButton(
                    enabled = title.trim().length >= 2,
                    onClick = {
                        val id = UUID.randomUUID().toString().take(8)
                        val slug = title.trim().replace(Regex("[^A-Za-z0-9]+"), "").take(12).ifBlank { "Room" }
                        val created = ParentCustomConversation(
                            id = "pconv_$id",
                            isChannel = isChannel,
                            title = title.trim(),
                            description = desc.trim(),
                            groupTag = (if (isChannel) "CHN:" else "GRP:") + slug + id.take(3),
                            createdAtMs = System.currentTimeMillis(),
                        )
                        val next = listOf(created) + customConvs
                        customConvs = next
                        ParentSuiteLocalPrefs.saveCustomConversations(context, orgId, next)
                        showCreateDialog = false
                        activeConv = ParentConvUiItem(created.id, created.isChannel, created.title, created.description, if (isChannel) "campus" else "group", created.groupTag, true)
                    },
                ) { Text(parentUiStr(isHindi, "बनाएँ", "Create")) }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text(parentUiStr(isHindi, "रद्द", "Cancel")) } },
        )
    }

    if (showFeedbackDesk) {
        ParentFeedbackModuleSheet(summary = summary, isHindi = isHindi, onDismiss = { showFeedbackDesk = false })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ParentThreadScreen(
    conv: ParentConvUiItem,
    messages: List<ParentCommunityPostItem>,
    pinnedIds: Set<String>,
    isHindi: Boolean,
    authorName: String,
    onBack: () -> Unit,
    onLike: (ParentCommunityPostItem) -> Unit,
    onTogglePin: (ParentCommunityPostItem) -> Unit,
    onSend: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var draft by remember { mutableStateOf("") }
    var showEmoji by remember { mutableStateOf(false) }
    var replyTo by remember { mutableStateOf<String?>(null) }

    Column(modifier = modifier.fillMaxSize().imePadding()) {
        AppTopBar(title = conv.title, subtitle = conv.description, onBackClick = onBack)
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp),
            reverseLayout = true,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 8.dp),
        ) {
            items(messages, key = { it.id }) { msg ->
                val isMine = msg.authorAlias.equals(authorName, ignoreCase = true)
                val pinned = msg.id in pinnedIds
                Column(Modifier.fillMaxWidth(), horizontalAlignment = if (isMine) Alignment.End else Alignment.Start) {
                    Surface(
                        color = if (isMine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.widthIn(max = 290.dp),
                    ) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("${msg.authorAlias} · ${msg.authorRole}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Text(msg.body, style = MaterialTheme.typography.bodyMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(formatParentTime(msg.createdAtMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                FilterChip(selected = false, onClick = { onLike(msg) }, label = { Text("${msg.likes}") }, leadingIcon = { Icon(Icons.Rounded.ThumbUp, null, Modifier.size(14.dp)) })
                                TextButton(onClick = { replyTo = "@${msg.authorAlias}: ${msg.body.take(36)}" }) { Text(parentUiStr(isHindi, "जवाब", "Reply")) }
                                IconButton(onClick = { onTogglePin(msg) }) {
                                    Icon(Icons.Rounded.Star, contentDescription = parentUiStr(isHindi, "पिन करें", "Pin"), tint = if (pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
        Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                replyTo?.let { r ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(r, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        IconButton(onClick = { replyTo = null }) { Icon(Icons.Rounded.Close, contentDescription = parentUiStr(isHindi, "बंद", "Close")) }
                    }
                }
                if (showEmoji) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PARENT_QUICK_EMOJIS.forEach { e ->
                            FilterChip(selected = false, onClick = { draft = (draft + e).take(700) }, label = { Text(e) })
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = showEmoji, onClick = { showEmoji = !showEmoji }, label = { Text("😊") })
                    FormField(value = draft, onValueChange = { draft = it.take(700) }, label = parentUiStr(isHindi, "संदेश लिखें…", "Type message…"), singleLine = false, modifier = Modifier.weight(1f))
                    IconButton(onClick = {
                        if (draft.isNotBlank()) {
                            onSend(replyTo?.let { "[$it]\n" }.orEmpty() + draft.trim())
                            draft = ""; replyTo = null; showEmoji = false
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = parentUiStr(isHindi, "भेजें", "Send"), tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

private fun loadCachedParentPosts(context: Context, orgId: String): List<ParentCommunityPostItem> {
    val raw = ParentSuiteLocalPrefs.loadCommunityPostsJson(context, orgId) ?: return emptyList()
    return runCatching {
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(ParentCommunityPostItem(o.optString("id"), o.optString("channel", "campus"), o.optString("authorAlias", "Parent"), o.optString("body"), o.optInt("likes"), o.optString("groupTag", "General"), o.optString("authorRole", "Parent"), o.optLong("createdAtMs")))
            }
        }
    }.getOrDefault(emptyList())
}

private fun saveCachedParentPosts(context: Context, orgId: String, list: List<ParentCommunityPostItem>) {
    val arr = JSONArray()
    list.take(40).forEach { p ->
        arr.put(JSONObject().apply {
            put("id", p.id); put("channel", p.channel); put("authorAlias", p.authorAlias)
            put("body", p.body); put("likes", p.likes); put("groupTag", p.groupTag)
            put("authorRole", p.authorRole); put("createdAtMs", p.createdAtMs)
        })
    }
    ParentSuiteLocalPrefs.saveCommunityPostsJson(context, arr.toString(), orgId)
}

internal fun decodeParentPhoto(base64: String): android.graphics.Bitmap? {
    if (base64.isBlank()) return null
    return runCatching {
        val bytes = Base64.decode(base64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull()
}

private fun formatParentTime(tsMs: Long): String {
    if (tsMs <= 0L) return ""
    return runCatching { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(tsMs)) }.getOrDefault("")
}
