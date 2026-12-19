package ai.exelyn.orbit.browser.webview

import android.content.Context
import android.content.SharedPreferences
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import android.view.ContextThemeWrapper
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import ai.exelyn.orbit.R
import ai.exelyn.orbit.ui.theme.ThemeMode
import ai.exelyn.orbit.ui.theme.AppearancePrefs
import ai.exelyn.orbit.util.get
import ai.exelyn.orbit.util.ignoreErrors

class WebContentContext(base: Context, private var dark: Boolean) :
    ContextThemeWrapper(base, WebAppearance.styleFor(dark)) {

    private var overrideResources: Resources? = null
    private var baseConfiguration: Configuration? = null
    private var dispatchedConfiguration: Configuration? = null
    private var cachedDark: Boolean? = null

    override fun getResources(): Resources {
        val baseConfig = baseContext.resources.configuration
        val cached = overrideResources
        if (cached == null || cachedDark != dark || baseConfiguration?.diff(baseConfig) != 0) {
            overrideResources = WebAppearance.contentResources(baseContext, dark)
            baseConfiguration = Configuration(baseConfig)
            cachedDark = dark
        }
        return overrideResources!!
    }

    override fun getAssets(): AssetManager = getResources().assets

    fun update(webView: WebView, newDark: Boolean) {
        if (newDark != dark) {
            dark = newDark
            theme.applyStyle(WebAppearance.styleFor(newDark), true)
            overrideResources = null
        }
        val config = getResources().configuration
        if (dispatchedConfiguration?.diff(config) == 0) return
        dispatchedConfiguration = Configuration(config)
        ignoreErrors { webView.dispatchConfigurationChanged(Configuration(config)) }
    }
}

object WebAppearance {
    const val PREF_FOLLOW_APP_THEME = "web_follow_app_theme"
    const val DEFAULT_FOLLOW_APP_THEME = true
    const val DARK_MODE_STYLE_ID = "__orbit_dark_mode"

    fun followsAppTheme(prefs: SharedPreferences): Boolean =
        prefs.getBoolean(PREF_FOLLOW_APP_THEME, DEFAULT_FOLLOW_APP_THEME)

    internal fun styleFor(dark: Boolean): Int =
        if (dark) R.style.OrbitWebContentDark else R.style.OrbitWebContentLight

    private fun normalizedTheme(prefs: SharedPreferences): String =
        prefs[AppearancePrefs.THEME].trim().lowercase()

    private fun appDark(prefs: SharedPreferences, systemDark: Boolean): Boolean =
        when (normalizedTheme(prefs)) {
            ThemeMode.DARK -> true
            ThemeMode.LIGHT -> false
            else -> systemDark
        }

    fun webDark(prefs: SharedPreferences, follow: Boolean, systemDark: Boolean = ThemeMode.isSystemDark()): Boolean =
        if (follow) appDark(prefs, systemDark) else systemDark

    fun darkensPages(prefs: SharedPreferences, follow: Boolean = followsAppTheme(prefs)): Boolean =
        webDark(prefs, follow)

    fun signature(prefs: SharedPreferences): String {
        val follow = followsAppTheme(prefs)
        val dark = webDark(prefs, follow)
        return "${if (follow) "app" else "system"}-${if (dark) "dark" else "light"}"
    }

    // WebView decides dark rendering from the context configuration and theme, not from the
    // Compose palette, so both must be pinned to the requested scheme.
    internal fun contentResources(base: Context, dark: Boolean): Resources {
        val config = Configuration(base.resources.configuration)
        val night = if (dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
        config.uiMode = (config.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or night
        return base.createConfigurationContext(config).resources
    }

    fun contentContext(base: Context, prefs: SharedPreferences): Context =
        WebContentContext(base, webDark(prefs, followsAppTheme(prefs)))

    fun trackedContentContext(base: Context, prefs: SharedPreferences, follow: Boolean): Context =
        WebContentContext(base, webDark(prefs, follow))

    fun syncContentScheme(webView: WebView, prefs: SharedPreferences, follow: Boolean) {
        (webView.context as? WebContentContext)?.update(webView, webDark(prefs, follow))
    }

    fun applyDarkMode(
        settings: WebSettings,
        prefs: SharedPreferences,
        follow: Boolean = followsAppTheme(prefs),
        systemDark: Boolean = ThemeMode.isSystemDark()
    ) {
        val dark = webDark(prefs, follow, systemDark)
        // Whenever the effective web theme is dark, darken pages that have no dark theme of their own.
        applyDarkening(settings, algorithmic = dark, forceDark = dark, preferWebTheme = true)
    }

    fun applyForcedDarkMode(webView: WebView, dark: Boolean) {
        applyDarkening(webView.settings, dark, dark, true)
        (webView.context as? WebContentContext)?.update(webView, dark)
    }

    fun removeDarkModeStyle(webView: WebView) {
        ignoreErrors {
            webView.evaluateJavascript(
                "(function(){var s=document.getElementById('$DARK_MODE_STYLE_ID');if(s)s.remove();})()",
                null
            )
        }
    }

    fun applyViewportMode(settings: WebSettings) {
        // Honour the page's own viewport meta in both modes. Responsive sites then use
        // width=device-width on mobile, and overview mode keeps a wide page from being cropped.
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true
    }

    @Suppress("DEPRECATION")
    private fun applyDarkening(settings: WebSettings, algorithmic: Boolean, forceDark: Boolean, preferWebTheme: Boolean) {
        when {
            WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING) ->
                WebSettingsCompat.setAlgorithmicDarkeningAllowed(settings, algorithmic)
            WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK) -> {
                WebSettingsCompat.setForceDark(
                    settings,
                    if (forceDark) WebSettingsCompat.FORCE_DARK_ON else WebSettingsCompat.FORCE_DARK_OFF
                )
                if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK_STRATEGY)) {
                    WebSettingsCompat.setForceDarkStrategy(
                        settings,
                        if (preferWebTheme) WebSettingsCompat.DARK_STRATEGY_PREFER_WEB_THEME_OVER_USER_AGENT_DARKENING
                        else WebSettingsCompat.DARK_STRATEGY_WEB_THEME_DARKENING_ONLY
                    )
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    fun hasNativeDarkening(): Boolean =
        WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING) ||
            WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK)
}
