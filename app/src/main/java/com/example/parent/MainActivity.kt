package com.example.parent

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.LayoutDirection
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.parent.ads.AdManager
import com.example.parent.bus.AppForegroundRegistry
import com.example.parent.diagnostics.MaskedErrorLogRegistry
import com.example.parent.model.AppLanguage
import com.example.parent.model.ThemeMode
import com.example.parent.ui.navigation.SchoolParentApp
import com.example.parent.ui.state.AppScreen
import com.example.parent.ui.state.ParentAppViewModel
import com.example.parent.ui.theme.SchoolParentTheme
import java.util.Locale

class MainActivity : FragmentActivity() {

    private val viewModel: ParentAppViewModel by viewModels()
    private val adManager: AdManager by lazy { AdManager.getInstance(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.example.parent.data.ParentFirestoreProvider.prepareOnAppStart(applicationContext)
        com.example.parent.model.ParentRegionalLanguageRegistry.setActiveLanguageCode(
            com.example.parent.data.ParentSuiteLocalPrefs.getRegionalLanguageCode(applicationContext)
        )
        MaskedErrorLogRegistry.init(applicationContext)
        enableEdgeToEdge()
        viewModel.requestAdConsentOnLaunch(this)
        adManager.initializeConsentAndConfig(this)
        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (uiState.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                )
                onDispose {}
            }

            // Keep FLAG_SECURE active on authenticated screens whenever App Lock is enabled
            // so Android never captures sensitive report-card/fee thumbnails in Recents.
            val shouldSecureWindow = uiState.currentScreen == AppScreen.MAIN && uiState.appLock.isEnabled
            DisposableEffect(shouldSecureWindow) {
                if (shouldSecureWindow) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
                onDispose {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            val regionalLangCode by com.example.parent.model.ParentRegionalLanguageRegistry.activeLanguageCode.collectAsStateWithLifecycle()
            val effectiveLangCode = if (regionalLangCode != "en") regionalLangCode else uiState.language.code
            val isDevanagariScript = effectiveLangCode == "hi" || effectiveLangCode == "mr"

            LocalizedContextProvider(localeCode = effectiveLangCode) {
                SchoolParentTheme(
                    darkTheme = darkTheme,
                    isHindi = isDevanagariScript,
                ) {
                    key(effectiveLangCode) {
                        @OptIn(ExperimentalComposeUiApi::class)
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .semantics { testTagsAsResourceId = true }
                        ) {
                            SchoolParentApp(
                                uiState = uiState,
                                viewModel = viewModel,
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        AppForegroundRegistry.setForeground(true)
        viewModel.onAppForegroundChanged(true)
        adManager.onForegroundChanged(inForeground = true, activity = this)
    }

    override fun onStop() {
        if (!isChangingConfigurations) {
            AppForegroundRegistry.setForeground(false)
            viewModel.onAppForegroundChanged(false)
            adManager.onForegroundChanged(inForeground = false)
        }
        super.onStop()
    }
}

@Composable
private fun LocalizedContextProvider(
    localeCode: String,
    content: @Composable () -> Unit,
) {
    val baseContext = LocalContext.current
    val baseConfiguration = LocalConfiguration.current

    val (localizedContext, localizedConfig) = remember(baseContext, baseConfiguration, localeCode) {
        val locale = Locale.forLanguageTag(localeCode)
        Locale.setDefault(locale)
        val config = Configuration(baseConfiguration).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
        val res = baseContext.createConfigurationContext(config).resources
        val wrapped: Context = object : ContextWrapper(baseContext) {
            override fun getResources() = res
        }
        wrapped to config
    }
    val layoutDirection = if (localeCode == "ur") LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedConfig,
        LocalLayoutDirection provides layoutDirection,
        content = content,
    )
}
