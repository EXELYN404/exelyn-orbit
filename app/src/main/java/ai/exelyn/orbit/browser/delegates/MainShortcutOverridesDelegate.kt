package ai.exelyn.orbit.browser.delegates

import android.content.pm.ActivityInfo
import ai.exelyn.orbit.browser.MainActivity
import ai.exelyn.orbit.browser.ShortcutRuntime
import ai.exelyn.orbit.browser.webview.WebAccessibility
import ai.exelyn.orbit.parental.ParentalControls
import ai.exelyn.orbit.privacy.PrivacyGuard
import ai.exelyn.orbit.shortcuts.ShortcutLinkScope
import ai.exelyn.orbit.shortcuts.ShortcutOrientation
import ai.exelyn.orbit.shortcuts.ShortcutOverrides
import ai.exelyn.orbit.shortcuts.ShortcutStore
import ai.exelyn.orbit.shortcuts.WebAppShortcut
import ai.exelyn.orbit.tabs.BrowserTab

internal fun MainActivity.applyShortcutOverrides(shortcut: WebAppShortcut?) {
    val previous = uiState.shortcutOverrides
    uiState.activeShortcut = shortcut
    val overrides = shortcut?.overrides
    if (previous?.orientation != overrides?.orientation && fullscreenView == null) requestedOrientation = shortcutOrientation()
    window.decorView.keepScreenOn = overrides?.keepScreenOn == true
    PrivacyGuard.setScreenGuardOverride(this, overrides?.blockScreenshots == true)
    if (previous?.fullscreen != overrides?.fullscreen) applySystemUiVisibility()
    desktopMode.forced = overrides?.desktopMode
    tabManager.tabs.forEach { WebAccessibility.setFontSizeOverride(this, it.webView, shortcutOverridesFor(it)?.textZoom) }
    if (previous?.darkMode != overrides?.darkMode) tabManager.activeTab?.let { applyWebTheme(it) }
    activateShortcutRuntime()
    requireShortcutUnlock()
}

internal fun MainActivity.shortcutOverridesFor(tab: BrowserTab): ShortcutOverrides? =
    uiState.activeShortcut?.takeIf { tabManager.effectiveShortcutId(tab) == it.id }?.overrides

internal fun MainActivity.syncShortcutOverrides() {
    val shortcutId = tabManager.activeTab?.let { tabManager.effectiveShortcutId(it) }
    applyShortcutOverrides(shortcutId?.let { ShortcutStore.get(this, it) })
}

internal fun MainActivity.refreshActiveShortcut() {
    if (uiState.isShortcutFrameless) uiState.activeShortcut?.let { applyShortcutFrameless(it.id) }
    val forced = desktopMode.forced
    syncShortcutOverrides()
    if (desktopMode.forced != forced) reloadForShortcutDesktopMode()
    uiState.activeShortcut?.let { applyShortcutUserAgent(it.id, it.overrides.userAgent) }
}

internal fun MainActivity.activateShortcutRuntime() {
    val shortcut = uiState.activeShortcut
    ShortcutRuntime.activate(this, shortcut?.overrides, shortcut?.let { ShortcutLinkScope.siteOf(it.url) })
}

internal fun MainActivity.requireShortcutUnlock() {
    val shortcut = uiState.activeShortcut?.takeIf { it.overrides.appLock } ?: return
    PrivacyGuard.requireShortcutUnlock(this, shortcut.name)
}

internal fun MainActivity.shortcutOrientation(): Int = when (uiState.shortcutOverrides?.orientation) {
    ShortcutOrientation.AUTO -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
    ShortcutOrientation.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
    ShortcutOrientation.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
}

internal fun MainActivity.shortcutBypassesWebsiteBlocker(): Boolean =
    uiState.shortcutOverrides?.websiteBlockerOff == true && !ParentalControls.isProtected(this, ParentalControls.AREA_BLOCKER)

private fun MainActivity.reloadForShortcutDesktopMode() {
    val url = tabManager.activeTab?.webView?.url ?: return
    if (syncDesktopModeForUrl(url)) reloadActiveTabWithHeaders()
}
