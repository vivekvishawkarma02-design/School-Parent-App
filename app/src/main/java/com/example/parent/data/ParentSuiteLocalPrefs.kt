package com.example.parent.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.example.parent.model.ParentInstitutionMode

/**
 * Device-local SharedPreferences store for Parent UI suite extensions (School vs Coaching mode,
 * visual fee preferences, offline mini-game best scores) without modifying ParentAppViewModel line caps
 * or Firestore schemas.
 */
object ParentSuiteLocalPrefs {
    private const val PREFS_NAME = "parent_suite_local_extensions"
    private const val KEY_INSTITUTION_MODE = "institution_mode_override"
    private const val KEY_REGIONAL_LANG_CODE = "regional_language_code"
    private const val KEY_FEE_CARD_TEMPLATE = "parent_fee_card_template"
    private const val KEY_CHESS_WINS = "parent_offline_chess_wins"
    private const val KEY_PARENT_COMMUNITY_POSTS = "parent_community_posts_json"
    private const val KEY_PARENT_UI_PATTERN = "parent_ui_pattern"
    private const val KEY_PARENT_UI_PATTERN_OVERRIDE = "parent_ui_pattern_override"
    private const val KEY_SCHOOL_DEFAULT_UI_PATTERN = "parent_school_default_ui_pattern"
    private const val KEY_COMPLETED_STUDY_RESOURCES = "parent_completed_study_ids"
    private const val KEY_ACKNOWLEDGED_CIRCULAR_IDS = "parent_acknowledged_circular_ids"
    private const val KEY_CACHED_SUITE_BANNER = "parent_cached_suite_banner"
    private const val KEY_STUDY_FOCUS_SESSIONS = "parent_study_focus_sessions"
    private const val KEY_USER_PROFILE_JSON = "parent_user_profile_json"
    private const val KEY_CUSTOM_CONVS_JSON = "parent_custom_convs_json"
    private const val KEY_PINNED_POST_IDS = "parent_pinned_post_ids"
    private const val KEY_AI_CHAT_HISTORY = "parent_ai_chat_history"

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getRegionalLanguageCode(context: Context): String {
        val stored = prefs(context).getString(KEY_REGIONAL_LANG_CODE, null)
        val fallback = if (!stored.isNullOrBlank()) stored else java.util.Locale.getDefault().language
        return com.example.parent.model.ParentRegionalLanguageRegistry.normalizeCode(fallback)
    }

    fun setRegionalLanguageCode(context: Context, code: String) {
        val clean = com.example.parent.model.ParentRegionalLanguageRegistry.normalizeCode(code)
        prefs(context).edit().putString(KEY_REGIONAL_LANG_CODE, clean).apply()
        com.example.parent.model.ParentRegionalLanguageRegistry.setActiveLanguageCode(clean)
    }

    fun getFeeCardTemplate(context: Context): String =
        prefs(context).getString(KEY_FEE_CARD_TEMPLATE, "MODERN") ?: "MODERN"

    fun setFeeCardTemplate(context: Context, template: String) {
        prefs(context).edit().putString(KEY_FEE_CARD_TEMPLATE, template).apply()
    }

    fun getOfflineChessWins(context: Context): Int =
        prefs(context).getInt(KEY_CHESS_WINS, 0)

    fun incrementOfflineChessWins(context: Context) {
        val next = getOfflineChessWins(context) + 1
        prefs(context).edit().putInt(KEY_CHESS_WINS, next).apply()
    }

    fun loadCommunityPostsJson(context: Context, orgId: String = ""): String? {
        val scopedKey = if (orgId.isNotBlank()) "${KEY_PARENT_COMMUNITY_POSTS}_${orgId.trim()}" else KEY_PARENT_COMMUNITY_POSTS
        return prefs(context).getString(scopedKey, null)
    }

    fun saveCommunityPostsJson(context: Context, json: String, orgId: String = "") {
        val scopedKey = if (orgId.isNotBlank()) "${KEY_PARENT_COMMUNITY_POSTS}_${orgId.trim()}" else KEY_PARENT_COMMUNITY_POSTS
        prefs(context).edit().putString(scopedKey, json).apply()
    }

    fun getInstitutionModeOverride(context: Context): ParentInstitutionMode? =
        ParentInstitutionMode.fromWire(prefs(context).getString(KEY_INSTITUTION_MODE, null))

    fun setInstitutionModeOverride(context: Context, mode: ParentInstitutionMode?) {
        val editor = prefs(context).edit()
        if (mode == null) {
            editor.remove(KEY_INSTITUTION_MODE)
        } else {
            editor.putString(KEY_INSTITUTION_MODE, mode.wireValue)
        }
        editor.apply()
    }

    @Composable
    fun rememberInstitutionModeOverride(
        context: Context = LocalContext.current.applicationContext
    ): MutableState<ParentInstitutionMode?> {
        val appContext = context.applicationContext
        val state = remember(appContext) {
            mutableStateOf(getInstitutionModeOverride(appContext))
        }
        DisposableEffect(appContext) {
            val sp = prefs(appContext)
            val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, changedKey ->
                if (changedKey == null || changedKey == KEY_INSTITUTION_MODE) {
                    state.value = getInstitutionModeOverride(appContext)
                }
            }
            sp.registerOnSharedPreferenceChangeListener(listener)
            onDispose { sp.unregisterOnSharedPreferenceChangeListener(listener) }
        }
        return state
    }

    fun isUiPatternOverridden(context: Context): Boolean =
        prefs(context).getBoolean(KEY_PARENT_UI_PATTERN_OVERRIDE, false)

    fun getSchoolDefaultUiPattern(context: Context): ParentUiPattern =
        ParentUiPattern.fromWire(prefs(context).getString(KEY_SCHOOL_DEFAULT_UI_PATTERN, null))

    fun setSchoolDefaultUiPattern(context: Context, pattern: ParentUiPattern) {
        prefs(context).edit()
            .putString(KEY_SCHOOL_DEFAULT_UI_PATTERN, pattern.wireValue)
            .apply()
    }

    fun resolveEffectiveUiPattern(context: Context): ParentUiPattern {
        val sp = prefs(context)
        if (sp.getBoolean(KEY_PARENT_UI_PATTERN_OVERRIDE, false)) {
            return ParentUiPattern.fromWire(sp.getString(KEY_PARENT_UI_PATTERN, null))
        }
        val schoolDefault = sp.getString(KEY_SCHOOL_DEFAULT_UI_PATTERN, null)
        if (!schoolDefault.isNullOrBlank()) {
            return ParentUiPattern.fromWire(schoolDefault)
        }
        return ParentUiPattern.fromWire(sp.getString(KEY_PARENT_UI_PATTERN, null))
    }

    fun getParentUiPattern(context: Context): ParentUiPattern =
        resolveEffectiveUiPattern(context)

    fun setParentUiPatternOverride(context: Context, pattern: ParentUiPattern) {
        prefs(context).edit()
            .putString(KEY_PARENT_UI_PATTERN, pattern.wireValue)
            .putBoolean(KEY_PARENT_UI_PATTERN_OVERRIDE, true)
            .apply()
    }

    fun setParentUiPattern(context: Context, pattern: ParentUiPattern) {
        setParentUiPatternOverride(context, pattern)
    }

    fun clearUiPatternOverride(context: Context) {
        prefs(context).edit()
            .putBoolean(KEY_PARENT_UI_PATTERN_OVERRIDE, false)
            .remove(KEY_PARENT_UI_PATTERN)
            .apply()
    }

    @Composable
    fun rememberParentUiPattern(
        context: Context = LocalContext.current.applicationContext
    ): MutableState<ParentUiPattern> {
        val appContext = context.applicationContext
        val state = remember(appContext) {
            mutableStateOf(resolveEffectiveUiPattern(appContext))
        }
        DisposableEffect(appContext) {
            val sp = prefs(appContext)
            val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, changedKey ->
                if (changedKey == null ||
                    changedKey == KEY_PARENT_UI_PATTERN ||
                    changedKey == KEY_PARENT_UI_PATTERN_OVERRIDE ||
                    changedKey == KEY_SCHOOL_DEFAULT_UI_PATTERN
                ) {
                    state.value = resolveEffectiveUiPattern(appContext)
                }
            }
            sp.registerOnSharedPreferenceChangeListener(listener)
            onDispose { sp.unregisterOnSharedPreferenceChangeListener(listener) }
        }
        return state
    }

    fun getAcknowledgedCircularIds(context: Context): Set<String> =
        prefs(context).getStringSet(KEY_ACKNOWLEDGED_CIRCULAR_IDS, emptySet())?.toSet().orEmpty()

    fun isCircularAcknowledged(context: Context, noticeId: String): Boolean {
        val clean = noticeId.trim()
        return clean.isNotEmpty() && clean in getAcknowledgedCircularIds(context)
    }

    fun markCircularAcknowledged(context: Context, noticeId: String) {
        val clean = noticeId.trim()
        if (clean.isEmpty()) return
        val next = getAcknowledgedCircularIds(context) + clean
        prefs(context).edit().putStringSet(KEY_ACKNOWLEDGED_CIRCULAR_IDS, next).apply()
    }

    fun getCompletedStudyResourceIds(context: Context): Set<String> =
        prefs(context).getStringSet(KEY_COMPLETED_STUDY_RESOURCES, emptySet())?.toSet().orEmpty()

    fun markStudyResourceCompleted(context: Context, id: String) {
        val clean = id.trim()
        if (clean.isEmpty()) return
        val next = getCompletedStudyResourceIds(context) + clean
        prefs(context).edit().putStringSet(KEY_COMPLETED_STUDY_RESOURCES, next).apply()
    }

    fun getCachedSuiteBanner(context: Context): String =
        prefs(context).getString(KEY_CACHED_SUITE_BANNER, "").orEmpty()

    fun setCachedSuiteBanner(context: Context, banner: String) {
        prefs(context).edit().putString(KEY_CACHED_SUITE_BANNER, banner.trim().take(280)).apply()
    }

    fun getFocusSessionsCompleted(context: Context): Int =
        prefs(context).getInt(KEY_STUDY_FOCUS_SESSIONS, 0).coerceAtLeast(0)

    fun incrementFocusSessionsCompleted(context: Context): Int {
        val next = getFocusSessionsCompleted(context) + 1
        prefs(context).edit().putInt(KEY_STUDY_FOCUS_SESSIONS, next).apply()
        return next
    }

    fun loadUserProfile(context: Context, uid: String): ParentUserProfileData {
        val raw = prefs(context).getString("${KEY_USER_PROFILE_JSON}_${uid.ifBlank { "local" }}", null)
            ?: return ParentUserProfileData(uid = uid)
        return runCatching {
            val obj = org.json.JSONObject(raw)
            ParentUserProfileData(
                uid = uid,
                displayName = obj.optString("displayName", ""),
                phone = obj.optString("phone", ""),
                address = obj.optString("address", ""),
                bio = obj.optString("bio", ""),
                photoBase64 = obj.optString("photoBase64", ""),
                updatedAtMs = obj.optLong("updatedAtMs", 0L),
            )
        }.getOrDefault(ParentUserProfileData(uid = uid))
    }

    fun saveUserProfile(context: Context, uid: String, profile: ParentUserProfileData) {
        val obj = org.json.JSONObject().apply {
            put("displayName", profile.displayName.trim().take(80))
            put("phone", profile.phone.trim().take(24))
            put("address", profile.address.trim().take(240))
            put("bio", profile.bio.trim().take(160))
            put("photoBase64", profile.photoBase64)
            put("updatedAtMs", if (profile.updatedAtMs > 0L) profile.updatedAtMs else System.currentTimeMillis())
        }
        prefs(context).edit().putString("${KEY_USER_PROFILE_JSON}_${uid.ifBlank { "local" }}", obj.toString()).apply()
    }

    fun loadCustomConversations(context: Context, orgId: String): List<ParentCustomConversation> {
        val raw = prefs(context).getString("${KEY_CUSTOM_CONVS_JSON}_${orgId.ifBlank { "default" }}", null)
            ?: return emptyList()
        return runCatching {
            val arr = org.json.JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id").trim()
                    val title = o.optString("title").trim()
                    val tag = o.optString("groupTag").trim()
                    if (id.isBlank() || title.isBlank() || tag.isBlank()) continue
                    add(
                        ParentCustomConversation(
                            id = id,
                            isChannel = o.optBoolean("isChannel", false),
                            title = title,
                            description = o.optString("description", ""),
                            groupTag = tag,
                            createdAtMs = o.optLong("createdAtMs", 0L),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveCustomConversations(context: Context, orgId: String, items: List<ParentCustomConversation>) {
        val arr = org.json.JSONArray()
        items.take(30).forEach { c ->
            arr.put(
                org.json.JSONObject().apply {
                    put("id", c.id)
                    put("isChannel", c.isChannel)
                    put("title", c.title)
                    put("description", c.description)
                    put("groupTag", c.groupTag)
                    put("createdAtMs", c.createdAtMs)
                },
            )
        }
        prefs(context).edit().putString("${KEY_CUSTOM_CONVS_JSON}_${orgId.ifBlank { "default" }}", arr.toString()).apply()
    }

    fun loadPinnedPostIds(context: Context, orgId: String): Set<String> =
        prefs(context).getStringSet("${KEY_PINNED_POST_IDS}_${orgId.ifBlank { "default" }}", emptySet())?.toSet().orEmpty()

    fun savePinnedPostIds(context: Context, orgId: String, ids: Set<String>) {
        prefs(context).edit().putStringSet("${KEY_PINNED_POST_IDS}_${orgId.ifBlank { "default" }}", ids).apply()
    }

    fun loadAiChatHistory(context: Context, uid: String): List<ParentAiChatMessage> {
        val raw = prefs(context).getString("${KEY_AI_CHAT_HISTORY}_${uid.ifBlank { "local" }}", null)
            ?: return emptyList()
        return runCatching {
            val arr = org.json.JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val t = o.optString("text").trim()
                    if (t.isBlank()) continue
                    add(ParentAiChatMessage(o.optString("id"), o.optBoolean("isUser", false), t, o.optLong("timestampMs", 0L)))
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveAiChatHistory(context: Context, uid: String, messages: List<ParentAiChatMessage>) {
        val arr = org.json.JSONArray()
        messages.takeLast(50).forEach { m ->
            arr.put(
                org.json.JSONObject().apply {
                    put("id", m.id)
                    put("isUser", m.isUser)
                    put("text", m.text.take(2000))
                    put("timestampMs", m.timestampMs)
                },
            )
        }
        prefs(context).edit().putString("${KEY_AI_CHAT_HISTORY}_${uid.ifBlank { "local" }}", arr.toString()).apply()
    }

    fun clearAll(context: Context) {
        prefs(context).edit().clear().apply()
    }
}

data class ParentUserProfileData(
    val uid: String = "",
    val displayName: String = "",
    val phone: String = "",
    val address: String = "",
    val bio: String = "",
    val photoBase64: String = "",
    val updatedAtMs: Long = 0L,
) {
    val completenessPercent: Int
        get() {
            var count = 0
            if (displayName.isNotBlank()) count++
            if (phone.isNotBlank()) count++
            if (address.isNotBlank()) count++
            if (bio.isNotBlank()) count++
            if (photoBase64.isNotBlank()) count++
            return (count * 100) / 5
        }
}

data class ParentCustomConversation(
    val id: String,
    val isChannel: Boolean,
    val title: String,
    val description: String = "",
    val groupTag: String,
    val createdAtMs: Long = 0L,
)

data class ParentAiChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val timestampMs: Long = 0L,
)

enum class ParentUiPattern(
    val wireValue: String,
    val labelEn: String,
    val labelHi: String,
    val subtitleEn: String,
    val subtitleHi: String,
    val cardRadiusDp: Int,
    val borderWidthDp: Float,
    val isGlass: Boolean,
    val isPlayful: Boolean,
    val lightPrimaryHex: Long,
    val darkPrimaryHex: Long,
    val lightSurfaceHex: Long,
    val darkSurfaceHex: Long,
    val lightElevatedHex: Long,
    val darkElevatedHex: Long,
    val lightBorderHex: Long,
    val darkBorderHex: Long
) {
    AURORA_GLASS(
        "AURORA_GLASS", "Apple Liquid Glass", "एप्पल लिक्विड ग्लास",
        "Cupertino floating capsule dock, frosted depth & inset grouped cards", "क्यूपर्टिनो फ्लोटिंग पिल डॉक, फ्रॉस्टेड ग्लास और ग्रुप कार्ड",
        20, 1.0f, true, false,
        0xFF0066CC, 0xFF60A5FA, 0xFFFFFFFF, 0xFF121B2E, 0xFFEAF1FA, 0xFF1A2640, 0xFF94A3B8, 0xFF475569
    ),
    CLEAN_PAPER(
        "CLEAN_PAPER", "Classic Vintage Register", "क्लासिक विंटेज रजिस्टर",
        "Matte ledger paper, serif masthead, double ink rules & docked bar", "पुराने जमाने की बही-खाता शैली, सेरिफ़ शीर्षक और डबल बॉर्डर",
        4, 1.5f, false, false,
        0xFF1B365D, 0xFFE6D3A3, 0xFFFAF6EE, 0xFF1D1A16, 0xFFEFE8D8, 0xFF26221C, 0xFF5C5343, 0xFF7A705E
    ),
    ROYAL_CAMPUS(
        "ROYAL_CAMPUS", "Android Material Expressive", "एंड्रॉइड एक्सप्रेसिव",
        "Material 3 tonal containers, squircle badges & expressive docked nav", "मटेरियल 3 टोनल कंटेनर, स्क्वर्कल बैज और डॉक्ड नेविगेशन बार",
        24, 1.0f, false, false,
        0xFF1D4ED8, 0xFF93C5FD, 0xFFFFFFFF, 0xFF151E32, 0xFFE8EFFC, 0xFF1D2842, 0xFF93C5FD, 0xFF3B82F6
    ),
    CARTOON_POP(
        "CARTOON_POP", "Cartoon Comic Pop", "कार्टून कॉमिक पॉप",
        "Bold comic ink outlines, hard 2D offset shadows & yellow pop dock", "बोल्ड कॉमिक आउटलाइन, 2D ऑफ़सेट शैडो और पॉप डॉक स्टाइल",
        22, 2.25f, false, true,
        0xFF6D28D9, 0xFFF472B6, 0xFFFFFFFF, 0xFF201B3B, 0xFFFEF08A, 0xFF2D2654, 0xFF18181B, 0xFFFDE047
    ),
    EMERALD_SCHOLAR(
        "EMERALD_SCHOLAR", "Bento Grid Studio", "बेंटो ग्रिड स्टूडियो",
        "Asymmetric Bento mosaic tiles, botanical emerald & studio dot header", "बेंटो मोज़ेक टाइल लेआउट और ताज़ा बॉटैनिकल स्टूडियो डिज़ाइन",
        22, 1.25f, false, false,
        0xFF047857, 0xFF34D399, 0xFFFFFFFF, 0xFF0F261E, 0xFFE1F5EB, 0xFF153429, 0xFF6EE7B7, 0xFF10B981
    ),
    SUNSET_TERRACOTTA(
        "SUNSET_TERRACOTTA", "Horizon Split Deck", "होराइज़न स्प्लिट डेक",
        "Left terracotta spine accent cards, notch bottom bar & warm clay canvas", "बायाँ टेराकोटा स्पाइन स्ट्राइप कार्ड और क्लीन नॉच बार",
        16, 1.25f, false, false,
        0xFFC2410C, 0xFFFB923C, 0xFFFFFFFF, 0xFF261610, 0xFFFFEAD7, 0xFF341F17, 0xFFEA580C, 0xFFF97316
    ),
    MIDNIGHT_CYBER(
        "MIDNIGHT_CYBER", "Command Telemetry HUD", "कमांड टेलीमेट्री HUD",
        "Chamfered cut corners, cyan HUD corner brackets & monospace telemetry", "कट-कॉर्नर फ्रेम, स्यान HUD ब्रैकेट और मोनोस्पेस रीडआउट",
        14, 1.5f, true, false,
        0xFF0369A1, 0xFF22D3EE, 0xFFF5FBFE, 0xFF0A1424, 0xFFDCF2FA, 0xFF101E33, 0xFF0284C7, 0xFF06B6D4
    ),
    PASTEL_CLOUD(
        "PASTEL_CLOUD", "Soft Montessori Clay", "सॉफ्ट मोंटेसरी क्ले",
        "Extra-plush 28dp pillow cards, spacious breathing layout & cloud capsule", "मुलायम 28dp पिलो कार्ड, खुली जगह और क्लाउड पिल नेविगेशन",
        28, 1.25f, true, true,
        0xFF6D28D9, 0xFFC4B5FD, 0xFFFFFFFF, 0xFF1D1733, 0xFFEFEBFF, 0xFF261F42, 0xFFC4B5FD, 0xFF8B5CF6
    ),
    CLASSIC_SLATE(
        "CLASSIC_SLATE", "Swiss Editorial Minimal", "स्विस एडिटोरियल मिनिमल",
        "Monochrome newspaper grid, sharp hairline rules & red editorial accent", "मोनोक्रोम न्यूज़पेपर कॉलम, शार्प हेयरलाइन और रेड एक्सेंट",
        4, 1.0f, false, false,
        0xFFB91C1C, 0xFFF87171, 0xFFFFFFFF, 0xFF14171C, 0xFFF1F3F5, 0xFF1C2028, 0xFF1F2937, 0xFF64748B
    ),
    WARM_PARCHMENT(
        "WARM_PARCHMENT", "Academic Campus Folio", "एकेडमिक कैंपस फोलियो",
        "Top leather ribbon band, classic serif headings & sepia index bar", "ऊपरी रिबन पट्टी, सेरिफ़ शीर्षक और सेपिया कैंपस इंडेक्स",
        12, 1.5f, false, false,
        0xFF7C2D12, 0xFFFBBF24, 0xFFFFFDF5, 0xFF261D13, 0xFFF5E7C4, 0xFF322619, 0xFFB45309, 0xFFD97706
    );

    companion object {
        val flagshipPatterns: List<ParentUiPattern> = listOf(
            AURORA_GLASS,
            CLEAN_PAPER,
            CLASSIC_SLATE,
            MIDNIGHT_CYBER,
            WARM_PARCHMENT
        )

        fun fromWire(raw: String?): ParentUiPattern =
            entries.firstOrNull { it.wireValue.equals(raw?.trim(), ignoreCase = true) } ?: AURORA_GLASS
    }
}
