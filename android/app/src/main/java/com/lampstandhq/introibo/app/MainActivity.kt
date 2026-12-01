package com.lampstandhq.introibo.app

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.lampstandhq.introibo.storage.settings.AppTheme
import com.lampstandhq.introibo.storage.settings.FontSizeScale
import com.lampstandhq.introibo.storage.settings.SettingsRepository
import com.lampstandhq.introibo.ui.navigation.IntroiboNavHost
import com.lampstandhq.introibo.ui.onboarding.OnboardingScreen
import com.lampstandhq.introibo.ui.onboarding.SplashScreen
import com.lampstandhq.introibo.ui.theme.IntroiboTheme
import com.lampstandhq.introibo.ui.theme.LocalFontScale
import com.lampstandhq.introibo.ui.theme.LocalIntroiboTypography
import com.lampstandhq.introibo.ui.theme.introiboTypography
import com.lampstandhq.introibo.ui.theme.scaledMaterialTypography
import androidx.compose.material3.MaterialTheme

class MainActivity : ComponentActivity() {

    companion object {
        /** Intent action carrying a deep-link target (widget taps, etc.). */
        const val ACTION_DEEPLINK = "com.lampstandhq.introibo.action.DEEPLINK"

        /** String extra: "type:id[#pos]" wire string, or "widget:office" /
         *  "widget:prayer" (resolved against the clock when handled). */
        const val EXTRA_TARGET = "target"
    }

    /** Launcher-shortcut destination (a Screen route), consumed by the NavHost. */
    private val shortcutRoute = mutableStateOf<String?>(null)

    /** Widget/deep-link target wire string, consumed by the NavHost. */
    private val deepLinkTarget = mutableStateOf<String?>(null)

    private fun routeForIntent(intent: android.content.Intent?): String? = when (intent?.action) {
        "com.lampstandhq.introibo.action.MISSAL" -> "missal"
        "com.lampstandhq.introibo.action.OFFICE" -> "office"
        "com.lampstandhq.introibo.action.ROSARY" -> "rosary"
        else -> null
    }

    private fun consumeIntent(intent: android.content.Intent?) {
        routeForIntent(intent)?.let { shortcutRoute.value = it }
        if (intent?.action == ACTION_DEEPLINK) {
            intent.getStringExtra(EXTRA_TARGET)?.let { deepLinkTarget.value = it }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        // Replace the stored intent so a later recreation doesn't replay the
        // original launch intent's navigation.
        setIntent(intent)
        consumeIntent(intent)
    }

    /**
     * Transparent system bars with icon colours that follow the app theme,
     * not the phone's night mode. Android 15+ already forces edge-to-edge
     * for this target SDK; calling it here gives Android 14 and earlier
     * the same look instead of bars painted from the XML theme.
     */
    private fun applySystemBars(dark: Boolean) {
        val transparent = android.graphics.Color.TRANSPARENT
        val style = if (dark) SystemBarStyle.dark(transparent)
                    else SystemBarStyle.light(transparent, transparent)
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        applySystemBars(dark = false)
        super.onCreate(savedInstanceState)

        // Deferred from Application.onCreate so widget-alarm broadcasts that
        // wake a dead process don't pay for a search index they never use.
        // Both are idempotent and run off the main thread.
        com.lampstandhq.introibo.data.content.ContentStore.prepareSearchIndex()
        com.lampstandhq.introibo.data.content.ContentStore.prepareLinkGraph()
        // Only consume the launch intent on a FRESH start: on recreation
        // (rotation, theme change, process restore) getIntent() still returns
        // the original widget/shortcut intent, and re-consuming it would yank
        // the user back to the deep-link destination.
        if (savedInstanceState == null) {
            consumeIntent(intent)
        }

        setContent {
            val settingsRepo = remember { SettingsRepository(applicationContext) }

            val theme by settingsRepo.appTheme.collectAsState(initial = AppTheme.PARCHMENT)
            LaunchedEffect(theme) { applySystemBars(dark = theme == AppTheme.DARK) }
            val fontScale by settingsRepo.fontScale.collectAsState(
                initial = FontSizeScale.DEFAULT_VALUE
            )
            // Screens read ContentStore collections directly during
            // composition, so a vernacular switch must recompose the whole
            // tree AFTER the overlay swap. The Settings screen applies the
            // overlay; keying the tree on the language makes every screen
            // re-read the store. (Initial value matches what IntroiboApp
            // already applied at process start — no startup churn.)
            val vernacular by settingsRepo.vernacularLanguage.collectAsState(
                initial = com.lampstandhq.introibo.data.content.ContentStore.currentVernacular
            )

            val typography = introiboTypography(scale = fontScale)

            // Prime's Martyrology toggle feeds the office assembler directly.
            val primeMartyrology by settingsRepo.primeMartyrology.collectAsState(initial = true)
            com.lampstandhq.introibo.data.content.ContentStore.primeMartyrology = primeMartyrology
            // Roman or Monastic Breviary for the Office.
            val officeForm by settingsRepo.officeForm.collectAsState(
                initial = com.lampstandhq.introibo.storage.settings.OfficeForm.ROMAN
            )
            com.lampstandhq.introibo.data.content.ContentStore.officeForm = officeForm

            val prefs = remember {
                applicationContext.getSharedPreferences("introibo_onboarding", Context.MODE_PRIVATE)
            }
            val hasSeenOnboarding = prefs.getBoolean("has_seen_onboarding", false)

            var showSplash by rememberSaveable { mutableStateOf(true) }
            var onboardingDone by rememberSaveable { mutableStateOf(hasSeenOnboarding) }

            IntroiboTheme(themeKey = theme.rawValue) {
                CompositionLocalProvider(
                    LocalFontScale provides fontScale,
                    LocalIntroiboTypography provides typography,
                ) {
                  MaterialTheme(typography = scaledMaterialTypography(fontScale)) {
                    when {
                        showSplash -> {
                            SplashScreen(onFinished = { showSplash = false })
                        }
                        !onboardingDone -> {
                            // Keyed on the vernacular so the language chosen on
                            // the first page re-renders the rest of onboarding.
                            androidx.compose.runtime.key(vernacular) {
                                OnboardingScreen(onComplete = {
                                    prefs.edit().putBoolean("has_seen_onboarding", true).apply()
                                    onboardingDone = true
                                })
                            }
                        }
                        else -> {
                            androidx.compose.runtime.key(vernacular) {
                                IntroiboNavHost(
                                    shortcutRoute = shortcutRoute.value,
                                    onShortcutConsumed = { shortcutRoute.value = null },
                                    deepLinkTarget = deepLinkTarget.value,
                                    onDeepLinkConsumed = { deepLinkTarget.value = null },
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
