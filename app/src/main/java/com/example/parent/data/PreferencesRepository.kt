package com.example.parent.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.parent.BuildConfig
import com.example.parent.model.AppLanguage
import com.example.parent.model.AppLockGraceDelay
import com.example.parent.model.DebugDataSourceOverride
import com.example.parent.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import java.security.MessageDigest
import java.util.Locale

fun defaultDeviceLanguage(locale: Locale = Locale.getDefault()): AppLanguage =
    if (locale.language.equals(AppLanguage.HINDI.code, ignoreCase = true)) {
        AppLanguage.HINDI
    } else {
        AppLanguage.ENGLISH
    }

private val Context.parentPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "school_parent_prefs",
)

data class ConfirmedSchool(
    val orgId: String,
    val name: String,
    val code: String,
)

data class CachedBusRouteRecord(
    val routeJson: String,
    val updatedAtMs: Long,
    val fetchedAtMs: Long,
)

interface ParentPreferences {
    val languageFlow: Flow<AppLanguage>
    val themeModeFlow: Flow<ThemeMode>
    val selectedChildIdFlow: Flow<String?>
    val confirmedSchoolFlow: Flow<ConfirmedSchool?>
        get() = MutableStateFlow(null)
    val appLockEnabledFlow: Flow<Boolean>
        get() = MutableStateFlow(false)
    val appLockGraceDelayFlow: Flow<AppLockGraceDelay>
        get() = MutableStateFlow(AppLockGraceDelay.SECONDS_30)
    val crashReportsEnabledFlow: Flow<Boolean>
        get() = MutableStateFlow(BuildConfig.CRASHLYTICS_ENABLED_BY_DEFAULT)
    val lastTabKeyFlow: Flow<String?>
        get() = MutableStateFlow(null)
    val linkWrongAttemptsFlow: Flow<Int>
        get() = MutableStateFlow(0)
    val linkCooldownUntilMsFlow: Flow<Long>
        get() = MutableStateFlow(0L)
    val linkCooldownTierFlow: Flow<Int>
        get() = MutableStateFlow(0)
    val linkCooldownAnchorElapsedMsFlow: Flow<Long>
        get() = MutableStateFlow(0L)
    val linkCooldownDurationMsFlow: Flow<Long>
        get() = MutableStateFlow(0L)
    val debugDataSourceOverrideFlow: Flow<DebugDataSourceOverride>
        get() = MutableStateFlow(DebugDataSourceOverride.AUTO)
    val adLastInterstitialShownMsFlow: Flow<Long>
        get() = MutableStateFlow(0L)
    val adLastStartupShownMsFlow: Flow<Long>
        get() = MutableStateFlow(0L)
    val adFirstSessionStartedAtMsFlow: Flow<Long>
        get() = MutableStateFlow(0L)
    val adDailyInterstitialStateFlow: Flow<Pair<String, Int>>
        get() = MutableStateFlow("" to 0)
    val completedHomeworkTokensFlow: Flow<Set<String>>
        get() = MutableStateFlow(emptySet())
    val vibrationEnabledFlow: Flow<Boolean>
        get() = MutableStateFlow(true)
    val firstRunTipsDismissedFlow: Flow<Boolean>
        get() = MutableStateFlow(false)
    val hasCompletedFirstChildLinkFlow: Flow<Boolean>
        get() = MutableStateFlow(false)

    suspend fun setLanguage(language: AppLanguage)
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setSelectedChildId(childId: String)
    suspend fun clearSelectedChildId() {}
    suspend fun setConfirmedSchool(school: ConfirmedSchool) {}
    suspend fun clearConfirmedSchool() {}
    suspend fun setAppLockEnabled(enabled: Boolean) {}
    suspend fun setAppLockGraceDelay(delay: AppLockGraceDelay) {}
    suspend fun setCrashReportsEnabled(enabled: Boolean) {}
    suspend fun setLastTabKey(tabKey: String) {}
    suspend fun setLinkWrongAttempts(attempts: Int) {}
    suspend fun setLinkCooldownUntilMs(untilMs: Long) {}
    suspend fun setLinkCooldownState(
        wrongAttempts: Int,
        escalationTier: Int,
        anchorElapsedMs: Long,
        durationMs: Long,
    ) {}
    suspend fun setDebugDataSourceOverride(override: DebugDataSourceOverride) {}
    suspend fun setAdLastInterstitialShownMs(epochMs: Long) {}
    suspend fun setAdLastStartupShownMs(epochMs: Long) {}
    suspend fun setAdFirstSessionStartedAtMs(epochMs: Long) {}
    suspend fun setAdDailyInterstitialState(dateIst: String, count: Int) {}
    suspend fun setHomeworkDone(childKey: String, entryId: String, done: Boolean) {}
    suspend fun clearHomeworkTokensForChild(childKey: String) {}
    suspend fun setVibrationEnabled(enabled: Boolean) {}
    suspend fun setFirstRunTipsDismissed(dismissed: Boolean) {}
    suspend fun markFirstChildLinkCompleted() {}
    suspend fun getCachedBusRoute(orgId: String, busKey: String): CachedBusRouteRecord? = null
    suspend fun saveCachedBusRoute(orgId: String, busKey: String, record: CachedBusRouteRecord) {}
    suspend fun clearCachedBusRoute(orgId: String, busKey: String) {}
    suspend fun clearAllPreferences() {}
}

class PreferencesRepository internal constructor(
    private val dataStore: DataStore<Preferences>,
    private val defaultCrashReportsEnabled: Boolean = BuildConfig.CRASHLYTICS_ENABLED_BY_DEFAULT,
    private val defaultLanguageProvider: () -> AppLanguage = ::defaultDeviceLanguage,
) : ParentPreferences {

    constructor(
        context: Context,
        defaultCrashReportsEnabled: Boolean = BuildConfig.CRASHLYTICS_ENABLED_BY_DEFAULT,
    ) : this(context.parentPrefsDataStore, defaultCrashReportsEnabled, ::defaultDeviceLanguage)

    private object Keys {
        val LANGUAGE = stringPreferencesKey("app_language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SELECTED_CHILD_ID = stringPreferencesKey("selected_child_id")
        val CONFIRMED_SCHOOL_ORG_ID = stringPreferencesKey("confirmed_school_org_id")
        val CONFIRMED_SCHOOL_NAME = stringPreferencesKey("confirmed_school_name")
        val CONFIRMED_SCHOOL_CODE = stringPreferencesKey("confirmed_school_code")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val APP_LOCK_GRACE_DELAY = stringPreferencesKey("app_lock_grace_delay")
        val CRASH_REPORTS_ENABLED = booleanPreferencesKey("crash_reports_enabled")
        val LAST_TAB_KEY = stringPreferencesKey("last_tab_key")
        val LINK_WRONG_ATTEMPTS = intPreferencesKey("link_wrong_attempts")
        val LINK_COOLDOWN_UNTIL_MS = longPreferencesKey("link_cooldown_until_ms")
        val LINK_COOLDOWN_TIER = intPreferencesKey("link_cooldown_tier")
        val LINK_COOLDOWN_ANCHOR_ELAPSED_MS = longPreferencesKey("link_cooldown_anchor_elapsed_ms")
        val LINK_COOLDOWN_DURATION_MS = longPreferencesKey("link_cooldown_duration_ms")
        val DEBUG_DATA_SOURCE_OVERRIDE = stringPreferencesKey("debug_data_source_override")
        val AD_LAST_INTERSTITIAL_MS = longPreferencesKey("ad_last_interstitial_ms")
        val AD_LAST_STARTUP_MS = longPreferencesKey("ad_last_startup_ms")
        val AD_FIRST_SESSION_START_MS = longPreferencesKey("ad_first_session_start_ms")
        val AD_DAILY_INTERSTITIAL_DATE_IST = stringPreferencesKey("ad_daily_interstitial_date_ist")
        val AD_DAILY_INTERSTITIAL_COUNT = intPreferencesKey("ad_daily_interstitial_count")
        val HOMEWORK_DONE_TOKENS = stringSetPreferencesKey("homework_done_tokens_v1")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_feedback_enabled")
        val FIRST_RUN_TIPS_DISMISSED = booleanPreferencesKey("first_run_tips_dismissed")
        val HAS_COMPLETED_FIRST_CHILD_LINK = booleanPreferencesKey("has_completed_first_child_link")
    }

    override val languageFlow: Flow<AppLanguage> = dataStore.data.map { prefs ->
        when (prefs[Keys.LANGUAGE]) {
            AppLanguage.ENGLISH.code -> AppLanguage.ENGLISH
            AppLanguage.HINDI.code -> AppLanguage.HINDI
            else -> defaultLanguageProvider()
        }
    }

    override val themeModeFlow: Flow<ThemeMode> = dataStore.data.map { prefs ->
        when (prefs[Keys.THEME_MODE]) {
            ThemeMode.LIGHT.name -> ThemeMode.LIGHT
            ThemeMode.DARK.name -> ThemeMode.DARK
            else -> ThemeMode.SYSTEM
        }
    }

    override val selectedChildIdFlow: Flow<String?> = dataStore.data.map { prefs ->
        prefs[Keys.SELECTED_CHILD_ID]
    }

    override val confirmedSchoolFlow: Flow<ConfirmedSchool?> = dataStore.data.map { prefs ->
        val orgId = prefs[Keys.CONFIRMED_SCHOOL_ORG_ID]?.trim().orEmpty()
        val name = prefs[Keys.CONFIRMED_SCHOOL_NAME]?.trim().orEmpty()
        val code = prefs[Keys.CONFIRMED_SCHOOL_CODE]?.trim().orEmpty()
        if (orgId.isNotEmpty() && name.isNotEmpty()) {
            ConfirmedSchool(orgId = orgId, name = name, code = code)
        } else {
            null
        }
    }

    override val appLockEnabledFlow: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[Keys.APP_LOCK_ENABLED] ?: false
    }

    override val appLockGraceDelayFlow: Flow<AppLockGraceDelay> =
        dataStore.data.map { prefs ->
            AppLockGraceDelay.fromKey(prefs[Keys.APP_LOCK_GRACE_DELAY])
        }

    override val crashReportsEnabledFlow: Flow<Boolean> =
        dataStore.data.map { prefs ->
            prefs[Keys.CRASH_REPORTS_ENABLED] ?: defaultCrashReportsEnabled
        }

    override val lastTabKeyFlow: Flow<String?> = dataStore.data.map { prefs ->
        prefs[Keys.LAST_TAB_KEY]
    }

    override val linkWrongAttemptsFlow: Flow<Int> = dataStore.data.map { prefs ->
        prefs[Keys.LINK_WRONG_ATTEMPTS] ?: 0
    }

    override val linkCooldownUntilMsFlow: Flow<Long> = dataStore.data.map { prefs ->
        prefs[Keys.LINK_COOLDOWN_UNTIL_MS] ?: 0L
    }

    override val linkCooldownTierFlow: Flow<Int> = dataStore.data.map { prefs ->
        (prefs[Keys.LINK_COOLDOWN_TIER] ?: 0).coerceAtLeast(0)
    }

    override val linkCooldownAnchorElapsedMsFlow: Flow<Long> = dataStore.data.map { prefs ->
        (prefs[Keys.LINK_COOLDOWN_ANCHOR_ELAPSED_MS] ?: 0L).coerceAtLeast(0L)
    }

    override val linkCooldownDurationMsFlow: Flow<Long> = dataStore.data.map { prefs ->
        (prefs[Keys.LINK_COOLDOWN_DURATION_MS] ?: 0L).coerceAtLeast(0L)
    }

    override val debugDataSourceOverrideFlow: Flow<DebugDataSourceOverride> =
        dataStore.data.map { prefs ->
            val raw = prefs[Keys.DEBUG_DATA_SOURCE_OVERRIDE]
            DebugDataSourceOverride.entries.firstOrNull { it.name == raw }
                ?: DebugDataSourceOverride.AUTO
        }

    override val adLastInterstitialShownMsFlow: Flow<Long> =
        dataStore.data.map { prefs ->
            prefs[Keys.AD_LAST_INTERSTITIAL_MS] ?: 0L
        }

    override val adLastStartupShownMsFlow: Flow<Long> =
        dataStore.data.map { prefs ->
            prefs[Keys.AD_LAST_STARTUP_MS] ?: 0L
        }

    override val adFirstSessionStartedAtMsFlow: Flow<Long> =
        dataStore.data.map { prefs ->
            prefs[Keys.AD_FIRST_SESSION_START_MS] ?: 0L
        }

    override val adDailyInterstitialStateFlow: Flow<Pair<String, Int>> =
        dataStore.data.map { prefs ->
            val date = prefs[Keys.AD_DAILY_INTERSTITIAL_DATE_IST].orEmpty()
            val count = (prefs[Keys.AD_DAILY_INTERSTITIAL_COUNT] ?: 0).coerceAtLeast(0)
            date to count
        }

    override val completedHomeworkTokensFlow: Flow<Set<String>> =
        dataStore.data.map { prefs ->
            prefs[Keys.HOMEWORK_DONE_TOKENS].orEmpty()
        }

    override val vibrationEnabledFlow: Flow<Boolean> =
        dataStore.data.map { prefs ->
            prefs[Keys.VIBRATION_ENABLED] ?: true
        }

    override val firstRunTipsDismissedFlow: Flow<Boolean> =
        dataStore.data.map { prefs ->
            prefs[Keys.FIRST_RUN_TIPS_DISMISSED] ?: false
        }

    override val hasCompletedFirstChildLinkFlow: Flow<Boolean> =
        dataStore.data.map { prefs ->
            prefs[Keys.HAS_COMPLETED_FIRST_CHILD_LINK] ?: false
        }

    override suspend fun setLanguage(language: AppLanguage) {
        dataStore.edit { prefs ->
            prefs[Keys.LANGUAGE] = language.code
        }
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    override suspend fun setSelectedChildId(childId: String) {
        dataStore.edit { prefs ->
            prefs[Keys.SELECTED_CHILD_ID] = childId
        }
    }

    override suspend fun clearSelectedChildId() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.SELECTED_CHILD_ID)
        }
    }

    override suspend fun setConfirmedSchool(school: ConfirmedSchool) {
        dataStore.edit { prefs ->
            prefs[Keys.CONFIRMED_SCHOOL_ORG_ID] = school.orgId.trim()
            prefs[Keys.CONFIRMED_SCHOOL_NAME] = school.name.trim()
            prefs[Keys.CONFIRMED_SCHOOL_CODE] = school.code.trim()
        }
    }

    override suspend fun clearConfirmedSchool() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.CONFIRMED_SCHOOL_ORG_ID)
            prefs.remove(Keys.CONFIRMED_SCHOOL_NAME)
            prefs.remove(Keys.CONFIRMED_SCHOOL_CODE)
        }
    }

    override suspend fun setAppLockEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.APP_LOCK_ENABLED] = enabled
        }
    }

    override suspend fun setAppLockGraceDelay(delay: AppLockGraceDelay) {
        dataStore.edit { prefs ->
            prefs[Keys.APP_LOCK_GRACE_DELAY] = delay.key
        }
    }

    override suspend fun setCrashReportsEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.CRASH_REPORTS_ENABLED] = enabled
        }
    }

    override suspend fun setLastTabKey(tabKey: String) {
        dataStore.edit { prefs ->
            prefs[Keys.LAST_TAB_KEY] = tabKey
        }
    }

    override suspend fun setLinkWrongAttempts(attempts: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.LINK_WRONG_ATTEMPTS] = attempts.coerceAtLeast(0)
        }
    }

    override suspend fun setLinkCooldownUntilMs(untilMs: Long) {
        dataStore.edit { prefs ->
            prefs[Keys.LINK_COOLDOWN_UNTIL_MS] = untilMs.coerceAtLeast(0L)
        }
    }

    override suspend fun setLinkCooldownState(
        wrongAttempts: Int,
        escalationTier: Int,
        anchorElapsedMs: Long,
        durationMs: Long,
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.LINK_WRONG_ATTEMPTS] = wrongAttempts.coerceAtLeast(0)
            prefs[Keys.LINK_COOLDOWN_TIER] = escalationTier.coerceAtLeast(0)
            prefs[Keys.LINK_COOLDOWN_ANCHOR_ELAPSED_MS] = anchorElapsedMs.coerceAtLeast(0L)
            prefs[Keys.LINK_COOLDOWN_DURATION_MS] = durationMs.coerceAtLeast(0L)
            if (durationMs <= 0L) {
                prefs[Keys.LINK_COOLDOWN_UNTIL_MS] = 0L
            }
        }
    }

    override suspend fun setDebugDataSourceOverride(override: DebugDataSourceOverride) {
        dataStore.edit { prefs ->
            prefs[Keys.DEBUG_DATA_SOURCE_OVERRIDE] = override.name
        }
    }

    override suspend fun setAdLastInterstitialShownMs(epochMs: Long) {
        dataStore.edit { prefs ->
            prefs[Keys.AD_LAST_INTERSTITIAL_MS] = epochMs.coerceAtLeast(0L)
        }
    }

    override suspend fun setAdLastStartupShownMs(epochMs: Long) {
        dataStore.edit { prefs ->
            prefs[Keys.AD_LAST_STARTUP_MS] = epochMs.coerceAtLeast(0L)
        }
    }

    override suspend fun setAdFirstSessionStartedAtMs(epochMs: Long) {
        dataStore.edit { prefs ->
            prefs[Keys.AD_FIRST_SESSION_START_MS] = epochMs.coerceAtLeast(0L)
        }
    }

    override suspend fun setAdDailyInterstitialState(dateIst: String, count: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.AD_DAILY_INTERSTITIAL_DATE_IST] = dateIst.trim()
            prefs[Keys.AD_DAILY_INTERSTITIAL_COUNT] = count.coerceAtLeast(0)
        }
    }

    override suspend fun setHomeworkDone(childKey: String, entryId: String, done: Boolean) {
        val token = buildHomeworkDoneToken(childKey = childKey, entryId = entryId) ?: return
        dataStore.edit { prefs ->
            val existing = prefs[Keys.HOMEWORK_DONE_TOKENS].orEmpty().toMutableSet()
            if (done) {
                existing.add(token)
                if (existing.size > MAX_HOMEWORK_DONE_TOKENS) {
                    val trimmed = existing.toList().takeLast(MAX_HOMEWORK_DONE_TOKENS).toSet()
                    prefs[Keys.HOMEWORK_DONE_TOKENS] = trimmed
                } else {
                    prefs[Keys.HOMEWORK_DONE_TOKENS] = existing
                }
            } else {
                existing.remove(token)
                prefs[Keys.HOMEWORK_DONE_TOKENS] = existing
            }
        }
    }

    override suspend fun clearHomeworkTokensForChild(childKey: String) {
        val cleanChild = childKey.trim()
        if (cleanChild.isEmpty()) return
        val prefix = "$cleanChild\u0000"
        dataStore.edit { prefs ->
            val existing = prefs[Keys.HOMEWORK_DONE_TOKENS].orEmpty()
            val filtered = existing.filterNot { it.startsWith(prefix) }.toSet()
            if (filtered.isEmpty()) {
                prefs.remove(Keys.HOMEWORK_DONE_TOKENS)
            } else if (filtered.size != existing.size) {
                prefs[Keys.HOMEWORK_DONE_TOKENS] = filtered
            }
        }
    }

    override suspend fun setVibrationEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.VIBRATION_ENABLED] = enabled
        }
    }

    override suspend fun setFirstRunTipsDismissed(dismissed: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.FIRST_RUN_TIPS_DISMISSED] = dismissed
        }
    }

    override suspend fun markFirstChildLinkCompleted() {
        dataStore.edit { prefs ->
            prefs[Keys.HAS_COMPLETED_FIRST_CHILD_LINK] = true
        }
    }

    override suspend fun getCachedBusRoute(orgId: String, busKey: String): CachedBusRouteRecord? {
        val cleanOrg = orgId.trim()
        val cleanBus = busKey.trim()
        if (cleanOrg.isEmpty() || cleanBus.isEmpty()) return null
        val key = busRouteCacheKey(cleanOrg, cleanBus)
        val raw = dataStore.data.firstOrNull()?.get(key)?.trim().orEmpty()
        if (raw.isEmpty()) return null
        return runCatching {
            val obj = JSONObject(raw)
            val routeJson = obj.optString("routeJson", "")
            if (routeJson.isBlank()) return null
            CachedBusRouteRecord(
                routeJson = routeJson,
                updatedAtMs = obj.optLong("updatedAtMs", 0L).coerceAtLeast(0L),
                fetchedAtMs = obj.optLong("fetchedAtMs", 0L).coerceAtLeast(0L),
            )
        }.getOrNull()
    }

    override suspend fun saveCachedBusRoute(orgId: String, busKey: String, record: CachedBusRouteRecord) {
        val cleanOrg = orgId.trim()
        val cleanBus = busKey.trim()
        if (cleanOrg.isEmpty() || cleanBus.isEmpty() || record.routeJson.isBlank()) return
        val key = busRouteCacheKey(cleanOrg, cleanBus)
        val payload = JSONObject().apply {
            put("routeJson", record.routeJson)
            put("updatedAtMs", record.updatedAtMs.coerceAtLeast(0L))
            put("fetchedAtMs", record.fetchedAtMs.coerceAtLeast(0L))
        }.toString()
        dataStore.edit { prefs ->
            prefs[key] = payload
        }
    }

    override suspend fun clearCachedBusRoute(orgId: String, busKey: String) {
        val cleanOrg = orgId.trim()
        val cleanBus = busKey.trim()
        if (cleanOrg.isEmpty() || cleanBus.isEmpty()) return
        val key = busRouteCacheKey(cleanOrg, cleanBus)
        dataStore.edit { prefs ->
            prefs.remove(key)
        }
    }

    override suspend fun clearAllPreferences() {
        dataStore.edit { prefs ->
            prefs.clear()
        }
    }

    private fun busRouteCacheKey(orgId: String, busKey: String): Preferences.Key<String> {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$orgId\u0000$busKey".toByteArray(Charsets.UTF_8))
            .take(16)
            .joinToString("") { "%02x".format(it) }
        return stringPreferencesKey("bus_route_cache_$digest")
    }

    companion object {
        const val MAX_HOMEWORK_DONE_TOKENS = 500

        fun buildHomeworkDoneToken(childKey: String, entryId: String): String? {
            val cleanChild = childKey.trim()
            val cleanEntry = entryId.trim()
            if (cleanChild.isEmpty() || cleanEntry.isEmpty()) return null
            return "$cleanChild\u0000$cleanEntry"
        }

        fun extractEntryIdsForChild(tokens: Set<String>, childKey: String): Set<String> {
            val cleanChild = childKey.trim()
            if (cleanChild.isEmpty() || tokens.isEmpty()) return emptySet()
            val prefix = "$cleanChild\u0000"
            return tokens.mapNotNull { token ->
                if (token.startsWith(prefix)) token.removePrefix(prefix) else null
            }.toSet()
        }
    }
}
