package ai.exelyn.orbit.browser.delegates

import android.content.Intent
import androidx.lifecycle.lifecycleScope
import ai.exelyn.orbit.R
import ai.exelyn.orbit.browser.MainActivity
import ai.exelyn.orbit.browser.webview.OrbitWebView
import ai.exelyn.orbit.settings.SettingsActivity
import ai.exelyn.orbit.translation.OrbitTranslations
import ai.exelyn.orbit.translation.PREF_TRANSLATION_SHOW_BUTTON
import ai.exelyn.orbit.translation.TranslateBarRequest
import ai.exelyn.orbit.ui.showOrbitSnackbar
import kotlinx.coroutines.launch

private const val SETTINGS_DESTINATION_TRANSLATIONS = "translations"

internal fun MainActivity.setupTranslations() {
    uiState.showTranslateButton = prefs.getBoolean(PREF_TRANSLATION_SHOW_BUTTON, true)
}

internal fun MainActivity.onTranslationPrefChanged(key: String?) {
    if (key == PREF_TRANSLATION_SHOW_BUTTON) {
        uiState.showTranslateButton = prefs.getBoolean(PREF_TRANSLATION_SHOW_BUTTON, true)
    }
}

internal fun MainActivity.onTranslationOffered(view: OrbitWebView) {
    if (isFinishing || isDestroyed) return
    val tab = tabManager.activeTab ?: return
    if (tab.webView !== view) return
    if (uiState.translateBarRequest != null) return
    val state = view.translator.state.value
    if (!state.canTranslate || state.isRequested) return
    uiState.translateBarRequest = TranslateBarRequest(view, tab.id, allowSiteSetting = !tab.isIncognito, offered = true)
}

internal fun MainActivity.openTranslatePage() {
    val tab = tabManager.activeTab ?: return
    val view = tab.webView
    val url = view.url ?: return
    if (!url.startsWith("http://") && !url.startsWith("https://")) return
    if (uiState.translateBarRequest?.webView === view) {
        uiState.translateBarRequest = null
        return
    }
    uiState.translateBarRequest = TranslateBarRequest(view, tab.id, allowSiteSetting = !tab.isIncognito, offered = false)
}

internal fun MainActivity.translatePage(view: OrbitWebView, from: String, to: String) {
    OrbitTranslations.saveTarget(this, to)
    lifecycleScope.launch {
        val translated = view.translator.translate(from, to)
        val barShowsError = uiState.translateBarRequest?.webView === view && view.translator.state.value.error != null
        if (!translated && !isFinishing && !barShowsError) {
            showOrbitSnackbar(getString(R.string.translation_failed))
        }
    }
}

internal fun MainActivity.restoreTranslatedPage(view: OrbitWebView) {
    lifecycleScope.launch {
        if (!view.translator.restoreOriginal() && !isFinishing) {
            showOrbitSnackbar(getString(R.string.translation_restore_failed))
        }
    }
}

internal fun MainActivity.openTranslationSettings() {
    startActivity(
        Intent(this, SettingsActivity::class.java)
            .putExtra(SettingsActivity.EXTRA_OPEN_FRAGMENT, SETTINGS_DESTINATION_TRANSLATIONS)
    )
}
