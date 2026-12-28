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

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getRegionalLanguageCode(context: Context): String =
        com.example.parent.model.ParentRegionalLanguageRegistry.normalizeCode(
            prefs(context).getString(KEY_REGIONAL_LANG_CODE, "en")
        )

    fun setRegionalLanguageCode(context: Context, code: String) {
        val clean = com.example.parent.model.ParentRegionalLanguageRegistry.normalizeCode(code)
        prefs(context).edit().putString(KEY_REGIONAL_LANG_CODE, clean).apply()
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

    fun clearAll(context: Context) {
        prefs(context).edit().clear().apply()
    }
}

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
        "AURORA_GLASS", "Aurora Glass", "ऑरोरा ग्लास",
        "Frosted translucent glass depth & smooth pill cards", "हल्का ग्लास और मुलायम पिल डिज़ाइन",
        16, 1.0f, true, false,
        0xFF0066FF, 0xFF60A5FA, 0xF0FFFFFF, 0xE6141B2D, 0xFFFFFFFF, 0xE61E293B, 0x8094A3B8, 0x6664748B
    ),
    CLEAN_PAPER(
        "CLEAN_PAPER", "Clean Paper", "क्लीन पेपर",
        "Crisp high-contrast paper ledger edges", "साफ़ और उच्च-कंट्रास्ट पेपर कार्ड लेआउट",
        10, 1.25f, false, false,
        0xFF0F172A, 0xFFE2E8F0, 0xFFFFFFFF, 0xFF0F172A, 0xFFFFFFFF, 0xFF1E293B, 0xFF94A3B8, 0xFF475569
    ),
    ROYAL_CAMPUS(
        "ROYAL_CAMPUS", "Royal Campus", "रॉयल कैंपस",
        "Framed gold campus accent borders", "गोल्ड एक्सेंट बॉर्डर और प्रीमियम फ़िनिश",
        14, 1.5f, false, false,
        0xFF15437D, 0xFFD9B25F, 0xFFFFFCF3, 0xFF141D33, 0xFFFFFDF7, 0xFF1A2540, 0xFFB48228, 0xFFD9B25F
    ),
    CARTOON_POP(
        "CARTOON_POP", "Cartoon Pop", "कार्टून पॉप",
        "Playful rounded comic cards with bold vibrant outlines", "चंचल गोल कार्ड और रंगीन कॉमिक आउटलाइन",
        24, 2.5f, false, true,
        0xFF7C3AED, 0xFFF472B6, 0xFFFFFBEB, 0xFF1E1B4B, 0xFFFEF3C7, 0xFF2E2A6E, 0xFF1E1B4B, 0xFFFDE047
    ),
    EMERALD_SCHOLAR(
        "EMERALD_SCHOLAR", "Emerald Scholar", "एमरल्ड स्कॉलर",
        "Calm botanical green & ivory academic palette", "शांत हरित और आइवरी शैक्षणिक थीम",
        16, 1.25f, false, false,
        0xFF047857, 0xFF34D399, 0xFFF2FBF7, 0xFF0B221B, 0xFFE2F5EC, 0xFF123026, 0xFF10B981, 0xFF059669
    ),
    SUNSET_TERRACOTTA(
        "SUNSET_TERRACOTTA", "Sunset Terracotta", "सनसेट टेराकोटा",
        "Warm saffron, sandstone & clay Indian tones", "गर्म केसरिया और मिट्टी के सुंदर रंग",
        18, 1.25f, false, false,
        0xFFC2410C, 0xFFFB923C, 0xFFFFF7ED, 0xFF291A14, 0xFFFFEDD5, 0xFF3B231A, 0xFFEA580C, 0xFFF97316
    ),
    MIDNIGHT_CYBER(
        "MIDNIGHT_CYBER", "Midnight Cyber", "मिडनाइट साइबर",
        "Deep obsidian & electric cyan futuristic look", "गहरा ओब्सीडियन और इलेक्ट्रिक स्यान लुक",
        12, 1.5f, true, false,
        0xFF0891B2, 0xFF22D3EE, 0xFFECFEFF, 0xFF0B1220, 0xFFCFFAFE, 0xFF111C33, 0xFF06B6D4, 0xFF22D3EE
    ),
    PASTEL_CLOUD(
        "PASTEL_CLOUD", "Pastel Cloud", "पेस्टल क्लाउड",
        "Airy lavender, soft sky & cloud-pill comfort", "हल्का लैवेंडर और मुलायम बादल जैसा एहसास",
        22, 1.0f, true, true,
        0xFF6D28D9, 0xFFC4B5FD, 0xFFF5F3FF, 0xFF1D1830, 0xFFEDE9FE, 0xFF2A2246, 0xFFA78BFA, 0xFF8B5CF6
    ),
    CLASSIC_SLATE(
        "CLASSIC_SLATE", "Classic Slate", "क्लासिक स्लेट",
        "Executive graphite & cool steel precision", "पेशेवर ग्रेफ़ाइट और स्टील ब्लू फिनिश",
        10, 1.0f, false, false,
        0xFF334155, 0xFF94A3B8, 0xFFF8FAFC, 0xFF1E293B, 0xFFF1F5F9, 0xFF273449, 0xFF64748B, 0xFF475569
    ),
    WARM_PARCHMENT(
        "WARM_PARCHMENT", "Warm Parchment", "वॉर्म पार्चमेंट",
        "Eye-friendly sepia vintage library comfort", "आँखों के लिए आरामदायक सेपिया लाइब्रेरी लुक",
        14, 1.5f, false, false,
        0xFF92400E, 0xFFF59E0B, 0xFFFDF6E3, 0xFF261F17, 0xFFF5E8C7, 0xFF33291E, 0xFFB45309, 0xFFD97706
    );

    companion object {
        fun fromWire(raw: String?): ParentUiPattern =
            entries.firstOrNull { it.wireValue.equals(raw?.trim(), ignoreCase = true) } ?: AURORA_GLASS
    }
}
