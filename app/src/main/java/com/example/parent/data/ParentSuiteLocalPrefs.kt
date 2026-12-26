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

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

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

    fun clearAll(context: Context) {
        prefs(context).edit().clear().apply()
    }
}
