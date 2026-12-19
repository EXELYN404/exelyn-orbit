package ai.exelyn.orbit.browser.delegates

import android.content.Intent
import android.net.Uri
import ai.exelyn.orbit.browser.MainActivity
import ai.exelyn.orbit.browser.home.isOrbitHomeUrl
import ai.exelyn.orbit.browser.webview.WebAppearance
import ai.exelyn.orbit.settings.sitepermissions.SitePermissionDatabase
import ai.exelyn.orbit.settings.sitepermissions.SitePermissionManager
import ai.exelyn.orbit.settings.webtheme.WebThemeActivity
import ai.exelyn.orbit.tabs.BrowserTab
import ai.exelyn.orbit.util.registeredDomain

private fun webThemeHostOf(url: String?): String? {
    if (url.isNullOrEmpty() || !url.startsWith("http") || isOrbitHomeUrl(url)) return null
    return runCatching { Uri.parse(url).host }.getOrNull()?.takeIf { it.isNotEmpty() }
}

internal fun MainActivity.isWebThemeSaveStateEnabled(): Boolean =
    prefs.getString(WebThemeActivity.PREF_WEB_THEME_SAVE_STATE, WebThemeActivity.VALUE_DO_NOT_SAVE) ==
        WebThemeActivity.VALUE_SAVE_STATE

internal fun MainActivity.resolveWebThemeFollow(url: String?, incognito: Boolean): Boolean {
    if (isWebThemeSaveStateEnabled()) {
        val host = webThemeHostOf(url)
        if (host != null) {
            if (incognito) incognitoWebThemeOverrides[registeredDomain(host)]?.let { return it }
            when (SitePermissionManager.getState(this, host, SitePermissionDatabase.TYPE_WEB_THEME)) {
                SitePermissionDatabase.STATE_ALLOW -> return true
                SitePermissionDatabase.STATE_DENY -> return false
            }
        }
    }
    return webThemeSessionFollow ?: WebAppearance.followsAppTheme(prefs)
}

internal fun MainActivity.applyWebTheme(tab: BrowserTab) {
    shortcutOverridesFor(tab)?.darkMode?.let {
        WebAppearance.applyForcedDarkMode(tab.webView, it)
        syncDarkModeScript(tab, it)
        return
    }
    val follow = resolveWebThemeFollow(tab.pendingUrl ?: tab.webView.url ?: tab.url, tab.isIncognito)
    WebAppearance.applyDarkMode(tab.webView.settings, prefs, follow)
    WebAppearance.syncContentScheme(tab.webView, prefs, follow)
    syncDarkModeScript(tab, WebAppearance.darkensPages(prefs, follow))
}

internal fun MainActivity.applyWebThemeToAllTabs() {
    tabManager.tabs.forEach { applyWebTheme(it) }
}

internal fun MainActivity.applyWebThemePreferenceChange() {
    webThemeSessionFollow = null
    incognitoWebThemeOverrides.clear()
    applyWebDarkModeToAllTabs()
}

internal fun MainActivity.syncWebThemeForUrl(url: String) {
    val tab = tabManager.activeTab ?: return
    if (shortcutOverridesFor(tab)?.darkMode != null) return
    val follow = resolveWebThemeFollow(url, tab.isIncognito)
    WebAppearance.applyDarkMode(tab.webView.settings, prefs, follow)
    WebAppearance.syncContentScheme(tab.webView, prefs, follow)
    syncDarkModeScript(tab, WebAppearance.darkensPages(prefs, follow))
}

internal fun MainActivity.toggleWebTheme() {
    val tab = tabManager.activeTab ?: return
    val url = tab.webView.url
    val host = webThemeHostOf(url)
    val newFollow = !resolveWebThemeFollow(url, tab.isIncognito)
    if (host != null && isWebThemeSaveStateEnabled()) {
        if (tab.isIncognito) {
            incognitoWebThemeOverrides[registeredDomain(host)] = newFollow
        } else {
            SitePermissionManager.setState(
                this, host, SitePermissionDatabase.TYPE_WEB_THEME,
                if (newFollow) SitePermissionDatabase.STATE_ALLOW else SitePermissionDatabase.STATE_DENY
            )
        }
    } else if (host == null && !tab.isIncognito) {
        // Toggled from the home page: make the global choice persistent and visible in settings.
        prefs.edit().putBoolean(WebAppearance.PREF_FOLLOW_APP_THEME, newFollow).apply()
        webThemeSessionFollow = null
    } else {
        webThemeSessionFollow = newFollow
    }
    applyWebTheme(tab)
    tab.webView.reload()
}

internal fun MainActivity.openWebThemeSettings() {
    startActivity(Intent(this, WebThemeActivity::class.java))
}
