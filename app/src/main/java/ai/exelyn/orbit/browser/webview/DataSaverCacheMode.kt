package ai.exelyn.orbit.browser.webview

import android.content.Context
import android.content.SharedPreferences
import android.webkit.WebSettings
import android.webkit.WebView
import ai.exelyn.orbit.settings.datasaver.DataSaverSiteException
import ai.exelyn.orbit.settings.datasaver.DataSaverMode

internal object DataSaverCacheMode {

    fun prepare(context: Context, prefs: SharedPreferences, view: WebView, url: String?, isIncognito: Boolean) {
        if (isIncognito) return
        view.settings.cacheMode = if (shouldPreferCache(context, prefs, url)) {
            WebSettings.LOAD_CACHE_ELSE_NETWORK
        } else {
            WebSettings.LOAD_DEFAULT
        }
    }

    fun reset(view: WebView, isIncognito: Boolean) {
        if (isIncognito) return
        if (view.settings.cacheMode != WebSettings.LOAD_DEFAULT) {
            view.settings.cacheMode = WebSettings.LOAD_DEFAULT
        }
    }

    private fun shouldPreferCache(context: Context, prefs: SharedPreferences, url: String?): Boolean {
        if (url == null || !(url.startsWith("http://") || url.startsWith("https://"))) return false
        if (!DataSaverMode.isActive(prefs, DataSaverMode.CACHE_FIRST)) return false
        return !DataSaverSiteException.isExceptedUrl(context, url)
    }
}
