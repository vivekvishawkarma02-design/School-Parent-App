package com.example.parent.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.parent.model.AppLanguage
import com.example.parent.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.parentPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "school_parent_prefs",
)

interface ParentPreferences {
    val languageFlow: Flow<AppLanguage>
    val themeModeFlow: Flow<ThemeMode>
    val selectedChildIdFlow: Flow<String?>
    suspend fun setLanguage(language: AppLanguage)
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setSelectedChildId(childId: String)
}

class PreferencesRepository(private val context: Context) : ParentPreferences {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("app_language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SELECTED_CHILD_ID = stringPreferencesKey("selected_child_id")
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
}
