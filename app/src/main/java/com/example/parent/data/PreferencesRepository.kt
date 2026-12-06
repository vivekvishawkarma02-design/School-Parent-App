package com.example.parent.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.parent.BuildConfig
import com.example.parent.model.AppLanguage
import com.example.parent.model.AppLockGraceDelay
import com.example.parent.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

private val Context.parentPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "school_parent_prefs",
)

interface ParentPreferences {
    val languageFlow: Flow<AppLanguage>
    val themeModeFlow: Flow<ThemeMode>
    val selectedChildIdFlow: Flow<String?>
    val appLockEnabledFlow: Flow<Boolean>
        get() = MutableStateFlow(false)
    val appLockGraceDelayFlow: Flow<AppLockGraceDelay>
        get() = MutableStateFlow(AppLockGraceDelay.SECONDS_30)
    val crashReportsEnabledFlow: Flow<Boolean>
        get() = MutableStateFlow(BuildConfig.CRASHLYTICS_ENABLED_BY_DEFAULT)
    val lastTabKeyFlow: Flow<String?>
        get() = MutableStateFlow(null)

    suspend fun setLanguage(language: AppLanguage)
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setSelectedChildId(childId: String)
    suspend fun setAppLockEnabled(enabled: Boolean) {}
    suspend fun setAppLockGraceDelay(delay: AppLockGraceDelay) {}
    suspend fun setCrashReportsEnabled(enabled: Boolean) {}
    suspend fun setLastTabKey(tabKey: String) {}
}

class PreferencesRepository(
    private val context: Context,
    private val defaultCrashReportsEnabled: Boolean = BuildConfig.CRASHLYTICS_ENABLED_BY_DEFAULT,
) : ParentPreferences {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("app_language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SELECTED_CHILD_ID = stringPreferencesKey("selected_child_id")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val APP_LOCK_GRACE_DELAY = stringPreferencesKey("app_lock_grace_delay")
        val CRASH_REPORTS_ENABLED = booleanPreferencesKey("crash_reports_enabled")
        val LAST_TAB_KEY = stringPreferencesKey("last_tab_key")
    }

    override val languageFlow: Flow<AppLanguage> = context.parentPrefsDataStore.data.map { prefs ->
        when (prefs[Keys.LANGUAGE]) {
            AppLanguage.ENGLISH.code -> AppLanguage.ENGLISH
            else -> AppLanguage.HINDI
        }
    }

    override val themeModeFlow: Flow<ThemeMode> = context.parentPrefsDataStore.data.map { prefs ->
        when (prefs[Keys.THEME_MODE]) {
            ThemeMode.LIGHT.name -> ThemeMode.LIGHT
            ThemeMode.DARK.name -> ThemeMode.DARK
            else -> ThemeMode.SYSTEM
        }
    }

    override val selectedChildIdFlow: Flow<String?> = context.parentPrefsDataStore.data.map { prefs ->
        prefs[Keys.SELECTED_CHILD_ID]
    }

    override val appLockEnabledFlow: Flow<Boolean> = context.parentPrefsDataStore.data.map { prefs ->
        prefs[Keys.APP_LOCK_ENABLED] ?: false
    }

    override val appLockGraceDelayFlow: Flow<AppLockGraceDelay> =
        context.parentPrefsDataStore.data.map { prefs ->
            AppLockGraceDelay.fromKey(prefs[Keys.APP_LOCK_GRACE_DELAY])
        }

    override val crashReportsEnabledFlow: Flow<Boolean> =
        context.parentPrefsDataStore.data.map { prefs ->
            prefs[Keys.CRASH_REPORTS_ENABLED] ?: defaultCrashReportsEnabled
        }

    override val lastTabKeyFlow: Flow<String?> = context.parentPrefsDataStore.data.map { prefs ->
        prefs[Keys.LAST_TAB_KEY]
    }

    override suspend fun setLanguage(language: AppLanguage) {
        context.parentPrefsDataStore.edit { prefs ->
            prefs[Keys.LANGUAGE] = language.code
        }
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        context.parentPrefsDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    override suspend fun setSelectedChildId(childId: String) {
        context.parentPrefsDataStore.edit { prefs ->
            prefs[Keys.SELECTED_CHILD_ID] = childId
        }
    }

    override suspend fun setAppLockEnabled(enabled: Boolean) {
        context.parentPrefsDataStore.edit { prefs ->
            prefs[Keys.APP_LOCK_ENABLED] = enabled
        }
    }

    override suspend fun setAppLockGraceDelay(delay: AppLockGraceDelay) {
        context.parentPrefsDataStore.edit { prefs ->
            prefs[Keys.APP_LOCK_GRACE_DELAY] = delay.key
        }
    }

    override suspend fun setCrashReportsEnabled(enabled: Boolean) {
        context.parentPrefsDataStore.edit { prefs ->
            prefs[Keys.CRASH_REPORTS_ENABLED] = enabled
        }
    }

    override suspend fun setLastTabKey(tabKey: String) {
        context.parentPrefsDataStore.edit { prefs ->
            prefs[Keys.LAST_TAB_KEY] = tabKey
        }
    }
}
