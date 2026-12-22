package ai.exelyn.orbit.browser.delegates
import ai.exelyn.orbit.settings.datasaver.DataSaverBridge
import ai.exelyn.orbit.settings.datasaver.DataSaverMode
import ai.exelyn.orbit.settings.datasaver.DataSaverSiteException
import ai.exelyn.orbit.browser.find.openFind
import ai.exelyn.orbit.browser.webview.*
import ai.exelyn.orbit.browser.MainActivity

import android.annotation.SuppressLint
import android.content.Context
import androidx.preference.PreferenceManager
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.webkit.ServiceWorkerClientCompat
import androidx.webkit.ServiceWorkerControllerCompat
import androidx.webkit.UserAgentMetadata
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import ai.exelyn.orbit.downloads.OrbitDownloadManager
import ai.exelyn.orbit.downloads.DownloadFilenameResolver
import ai.exelyn.orbit.mediacapture.MediaCaptureDetector
import ai.exelyn.orbit.mediacapture.MediaCaptureStore
import ai.exelyn.orbit.mediacapture.MediaScanBridge
import ai.exelyn.orbit.quiver.engine.QuiverGuardWebIntegration
import ai.exelyn.orbit.tabs.BrowserTab
import ai.exelyn.orbit.profiles.WebProfiles
import ai.exelyn.orbit.userscripts.UserScriptBridge
import ai.exelyn.orbit.userscripts.UserScriptEngine
import ai.exelyn.orbit.util.get
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import ai.exelyn.orbit.browser.desktop.DesktopMode
import ai.exelyn.orbit.browser.home.CLINT_HOME_URL
import ai.exelyn.orbit.browser.home.HOMEPAGE_CLINT
import ai.exelyn.orbit.browser.home.HOMEPAGE_CUSTOM
import ai.exelyn.orbit.browser.home.HOMEPAGE_SEARCH_ENGINE
import ai.exelyn.orbit.browser.home.PREF_HOMEPAGE
import ai.exelyn.orbit.browser.home.PREF_HOMEPAGE_CUSTOM_URL
import ai.exelyn.orbit.browser.home.normalizeCustomHomepageUrl
import ai.exelyn.orbit.browser.searchEngineFor
import ai.exelyn.orbit.browser.searchHomeUrlFor
import ai.exelyn.orbit.browser.searchQueryUrlFor
import ai.exelyn.orbit.browser.video.VideoTakeoverBridge
import ai.exelyn.orbit.browser.lyn.LynCore
import ai.exelyn.orbit.browser.webview.PageScriptGuard
import ai.exelyn.orbit.browser.webview.WebAccessibility
import ai.exelyn.orbit.mediacapture.MediaCapturePrefs

@SuppressLint("SetJavaScriptEnabled")
internal fun MainActivity.createWebView(isIncognito: Boolean, profileId: String = WebProfiles.DEFAULT_ID): OrbitWebView {
    val webFollowsAppTheme = resolveWebThemeFollow(null, isIncognito)
    val webView = OrbitWebView(WebAppearance.trackedContentContext(this, prefs, webFollowsAppTheme))
    webView.incognitoTab = isIncognito
    webView.findRequestHandler = { text -> if (tabManager.activeTab?.webView === webView) openFind(text) }
    if (!isIncognito) WebProfiles.bind(webView, profileId) else WebProfiles.bind(webView, WebProfiles.incognitoProfileId())
    val settings = webView.settings
    settings.javaScriptEnabled = prefs.getBoolean("javascript_enabled", true)
    settings.domStorageEnabled = true
    settings.databaseEnabled = true
    settings.javaScriptCanOpenWindowsAutomatically = true
    settings.loadsImagesAutomatically = true
    settings.blockNetworkImage = false
    settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
    settings.setGeolocationEnabled(true)
    settings.cacheMode = if (isIncognito) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT
    settings.setSupportZoom(true)
    settings.setSupportMultipleWindows(true)
    settings.builtInZoomControls = true
    settings.displayZoomControls = false
    // New tabs always start mobile; desktop mode is applied per URL once the tab knows where it goes.
    WebAppearance.applyViewportMode(settings)
    settings.mediaPlaybackRequiresUserGesture = DataSaverMode.isActive(prefs, DataSaverMode.DISABLE_AUTOPLAY)
    settings.allowFileAccess = false
    settings.allowContentAccess = false
    settings.safeBrowsingEnabled = false
    settings.userAgentString = userAgentFor(false)
    applyUserAgentMetadata(webView, false)
    if (!isIncognito && WebViewFeature.isFeatureSupported(WebViewFeature.WEB_AUTHENTICATION)) {
        WebSettingsCompat.setWebAuthenticationSupport(settings, WebSettingsCompat.WEB_AUTHENTICATION_SUPPORT_FOR_APP)
    }
    // Cookies stay enabled for every tab. Incognito isolation comes from its own WebView
    // profile, not from disabling the shared cookie store, which used to break background tabs.
    val cookieManager = WebProfiles.cookieManagerFor(webView)
    cookieManager.setAcceptCookie(true)
    cookieManager.setAcceptThirdPartyCookies(
        webView,
        isIncognito || !prefs.getBoolean("block_third_party_cookies", false)
    )
    OrbitAutofill.apply(webView, isIncognito, prefs.getBoolean(OrbitAutofill.PREF_AUTOFILL_ENABLED, OrbitAutofill.DEFAULT_AUTOFILL_ENABLED))
    webView.addJavascriptInterface(NestedScrollBridge(), "NestedScrollBridge")
    webView.addJavascriptInterface(VideoTakeoverBridge(this, webView), "OrbitVideoBridge")
    webView.addJavascriptInterface(CanvasTouchBridge(), "CanvasTouchBridge")
    webView.addJavascriptInterface(BottomNavBridge(), "BottomNavBridge")
    webView.addJavascriptInterface(NotificationBridge(webView), "OrbitNotificationBridge")
    webView.addJavascriptInterface(ClipboardBridge(webView), "OrbitClipboardBridge")
    webView.addJavascriptInterface(UserScriptBridge(this, webView), "OrbitUserScriptBridge")
    webView.addJavascriptInterface(BlobDownloadBridge(), "BlobDownloadBridge")
    webView.addJavascriptInterface(SelectPickerBridge(webView), "SelectPickerBridge")
    webView.addJavascriptInterface(DateTimePickerBridge(this, webView), "DateTimePickerBridge")
    webView.addJavascriptInterface(ColorPickerBridge(this, webView), "ColorPickerBridge")
    webView.addJavascriptInterface(DataSaverBridge(applicationContext), "OrbitDataSaverBridge")
    webView.addJavascriptInterface(MediaScanBridge(prefs) { runCatching { tabManager.tabs.find { it.webView === webView }?.id }.getOrNull() }, MediaScanBridge.NAME)
    webView.addJavascriptInterface(webView.translator.bridge, "OrbitTranslateBridge")
    installBackgroundPlaybackBridge(webView)
    webView.destroyListener = {
        tabManager.tabs.firstOrNull { it.webView === webView }?.let { videoTakeoverScriptHandlers.remove(it.id) }
        onBackgroundPlaybackWebViewDestroyed(webView)
    }
    webView.keepVisibleInBackground = { keepsMediaAlive(webView) }

    QuiverGuardWebIntegration.attach(this, webView) {
        runCatching { tabManager.tabs.find { it.webView === webView }?.id }.getOrNull()
    }
    webView.setDownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
        if (tabManager.activeTab?.webView !== webView) return@setDownloadListener
        if (url.startsWith("blob:")) {
            val filename = DownloadFilenameResolver.resolve(url, contentDisposition, mimetype)
            webView.evaluateJavascript(blobDownloadScript(url, filename, mimetype), null)
            return@setDownloadListener
        }
        val filename = DownloadFilenameResolver.resolve(url, contentDisposition, mimetype)
        val referer = webView.url ?: ""
        val cookies = WebProfiles.cookieFor(WebProfiles.profileOf(webView), url)
        val addNew = { showDownloadDialog(url, filename, userAgent, referer, cookies) }
        val target = refreshLinkTargetFor(url, referer)
        if (target == null) {
            addNew()
        } else {
            offerRefreshLinkUpdate(
                target,
                onUpdate = { OrbitDownloadManager.updateDownloadUrl(target.downloadId, url, referer, cookies, referer) },
                onAddNew = addNew
            )
        }
    }
    WebAppearance.applyDarkMode(webView.settings, prefs, webFollowsAppTheme)
    setupLinkLongPress(webView)
    WebAccessibility.apply(this, webView)
    if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
        PageScriptGuard.add(webView, loadJsAsset("link_touch_tracker.js"), setOf("*"))
        PageScriptGuard.add(webView, loadJsAsset("image_hit_test.js"), setOf("*"))
        PageScriptGuard.add(webView, loadJsAsset("blob_url_keeper.js"), setOf("*"))
        PageScriptGuard.add(webView, loadJsAsset("web_notification_bridge.js"), setOf("*"))
        PageScriptGuard.add(webView, loadJsAsset("web_clipboard_bridge.js"), setOf("*"))
        PageScriptGuard.add(webView, loadJsAsset("select_picker.js"), setOf("*"))
        PageScriptGuard.add(webView, loadJsAsset("date_time_picker.js"), setOf("*"))
        PageScriptGuard.add(webView, loadJsAsset("color_picker.js"), setOf("*"))
        PageScriptGuard.add(webView, loadJsAsset("fullscreen_popup_guard.js"), setOf("*"))
        PageScriptGuard.add(webView, loadJsAsset(MediaScanBridge.ASSET), setOf("*"))
    }
    return webView
}

internal fun blobDownloadScript(url: String, filename: String, mimeType: String): String {
    val safeUrl = url.replace("\\", "\\\\").replace("'", "\\'")
    val safeFilename = filename.replace("\\", "\\\\").replace("'", "\\'")
    val safeMime = mimeType.replace("\\", "\\\\").replace("'", "\\'")
    return """
        (function(){
            fetch('$safeUrl')
                .then(function(r){return r.blob();})
                .then(function(blob){
                    var reader=new FileReader();
                    reader.onloadend=function(){
                        var b64=reader.result.split(',')[1];
                        BlobDownloadBridge.receiveBlob(b64,'$safeFilename',blob.type||'$safeMime');
                    };
                    reader.readAsDataURL(blob);
                })
                .catch(function(e){BlobDownloadBridge.onError(e.toString());});
        })();
    """.trimIndent()
}

internal fun MainActivity.installServiceWorkerMediaCapture() {
    if (!WebViewFeature.isFeatureSupported(WebViewFeature.SERVICE_WORKER_BASIC_USAGE) ||
        !WebViewFeature.isFeatureSupported(WebViewFeature.SERVICE_WORKER_SHOULD_INTERCEPT_REQUEST)
    ) return
    ServiceWorkerControllerCompat.getInstance().setServiceWorkerClient(object : ServiceWorkerClientCompat() {
        override fun shouldInterceptRequest(request: WebResourceRequest): WebResourceResponse? {
            val tabId = runCatching { tabManager.activeTab?.id }.getOrNull()
            val pageUrl = tabId?.let { MediaCaptureStore.pageUrlFor(it) }
            if (prefs[MediaCapturePrefs.ENABLED] && tabId != null) {
                MediaCaptureDetector.onRequestObserved(tabId, pageUrl, request)
            }
            return QuiverGuardWebIntegration.shouldInterceptServiceWorkerRequest(
                applicationContext, request, pageUrl, tabId
            )
        }
    })
}

internal fun MainActivity.buildDesktopHeaders(desktop: Boolean = desktopMode.enabled): Map<String, String>? =
    if (desktop) desktopClientHints() else null

internal fun Context.desktopClientHints(): Map<String, String> {
    val defaultUA = WebSettings.getDefaultUserAgent(this)
    val majorVersion = Regex("Chrome/(\\d+)").find(defaultUA)?.groupValues?.get(1) ?: "134"
    val secChUa = "\"Chromium\";v=\"" + majorVersion + "\", \"Not-A.Brand\";v=\"24\", \"Google Chrome\";v=\"" + majorVersion + "\""
    return mapOf(
        "Sec-CH-UA" to secChUa,
        "Sec-CH-UA-Mobile" to "?0",
        "Sec-CH-UA-Platform" to "\"Windows\""
    )
}

internal fun MainActivity.loadDataSaverJs(filename: String): String =
    "(function(){try{var h=location.hostname;var a=location.ancestorOrigins;if(a&&a.length){h=new URL(a[a.length-1]).hostname;}if(window.OrbitDataSaverBridge&&window.OrbitDataSaverBridge.isExcepted(h)){return;}}catch(e){}\n" +
        loadJsAsset(filename) + "\n})();"

internal fun MainActivity.isSaveDataActive(url: String? = null): Boolean =
    DataSaverMode.isActive(prefs, DataSaverMode.SEND_HEADER) &&
        !DataSaverSiteException.isExceptedUrl(this, url)

internal fun MainActivity.applyDataSaverSiteState(tab: BrowserTab, url: String) {
    if (!url.startsWith("http://") && !url.startsWith("https://")) return
    val active = DataSaverMode.isActive(prefs) && !DataSaverSiteException.isExceptedUrl(this, url)
    tab.webView.settings.mediaPlaybackRequiresUserGesture = active && prefs[DataSaverMode.DISABLE_AUTOPLAY]
}

internal fun MainActivity.refreshDataSaverSiteState() {
    tabManager.tabs.forEach { tab -> tab.webView.url?.let { applyDataSaverSiteState(tab, it) } }
}

internal fun MainActivity.isDataSaverBlockActive(): Boolean =
    DataSaverMode.isActive(prefs, DataSaverMode.BLOCK_PRELOAD)

internal fun MainActivity.isDataSaverVideoBlockActive(): Boolean =
    DataSaverMode.isActive(prefs, DataSaverMode.BLOCK_VIDEO)

internal fun MainActivity.isDataSaverScriptBlockActive(): Boolean =
    DataSaverMode.isActive(prefs, DataSaverMode.BLOCK_SCRIPTS)

internal fun MainActivity.addDataSaverMediaScript(tab: BrowserTab) {
    removeDataSaverMediaScript(tab)
    if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
    if (isDataSaverBlockActive()) {
        dataSaverMediaScriptHandlers[tab.id] = PageScriptGuard.add(tab.webView, loadDataSaverJs("data_saver_media.js"), setOf("*"))
    }
    if (isDataSaverVideoBlockActive()) {
        dataSaverVideoScriptHandlers[tab.id] = PageScriptGuard.add(tab.webView, loadDataSaverJs("block_video.js"), setOf("*"))
    }
    if (isDataSaverScriptBlockActive()) {
        dataSaverScriptBlockHandlers[tab.id] = PageScriptGuard.add(tab.webView, loadDataSaverJs("block_scripts.js"), setOf("*"))
    }
}

internal fun MainActivity.removeDataSaverMediaScript(tab: BrowserTab) {
    dataSaverMediaScriptHandlers.remove(tab.id)?.remove()
    dataSaverVideoScriptHandlers.remove(tab.id)?.remove()
    dataSaverScriptBlockHandlers.remove(tab.id)?.remove()
}

internal fun MainActivity.isDoNotTrackActive(): Boolean =
    prefs.getBoolean("do_not_track", true)

internal fun MainActivity.buildRequestHeaders(
    url: String? = null,
    desktop: Boolean = desktopMode.enabled
): Map<String, String>? {
    val headers = LinkedHashMap<String, String>()
    if (desktop) headers.putAll(desktopClientHints())
    if (isSaveDataActive(url)) headers["Save-Data"] = "on"
    if (isDoNotTrackActive()) headers["DNT"] = "1"
    if (isGlobalPrivacyControlActive()) headers["Sec-GPC"] = "1"
    return if (headers.isEmpty()) null else headers
}

internal fun MainActivity.addDoNotTrackScript(tab: BrowserTab) {
    removeDoNotTrackScript(tab)
    addPrivacyScripts(tab)
    if (!isDoNotTrackActive()) return
    if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
    doNotTrackScriptHandlers[tab.id] = PageScriptGuard.add(tab.webView, loadJsAsset("do_not_track.js"), setOf("*"))
}

internal fun MainActivity.removeDoNotTrackScript(tab: BrowserTab) {
    doNotTrackScriptHandlers.remove(tab.id)?.remove()
    removePrivacyScripts(tab)
}

internal fun MainActivity.reloadActiveTabWithHeaders() {
    val activeWebView = tabManager.activeTab?.webView
    val activeUrl = activeWebView?.url
    val reloadDesktop = activeWebView?.let { it.desktopHintsFor(it.appliedDesktopMode) } ?: desktopMode.enabled
    val reloadHeaders = buildRequestHeaders(activeUrl, reloadDesktop)
    if (activeWebView != null && reloadHeaders != null && activeUrl != null && activeUrl.startsWith("http")) {
        activeWebView.loadUrl(activeUrl, reloadHeaders)
    } else {
        activeWebView?.reload()
    }
}

internal fun MainActivity.applyDoNotTrackSettings() {
    tabManager.tabs.forEach { addDoNotTrackScript(it) }
    reloadActiveTabWithHeaders()
}

internal fun MainActivity.addSaveDataScript(tab: BrowserTab) {
    removeSaveDataScript(tab)
    if (!isSaveDataActive()) return
    if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
    saveDataScriptHandlers[tab.id] = PageScriptGuard.add(tab.webView, loadDataSaverJs("save_data.js"), setOf("*"))
}

internal fun MainActivity.removeSaveDataScript(tab: BrowserTab) {
    saveDataScriptHandlers.remove(tab.id)?.remove()
}

internal fun MainActivity.buildUserAgent(): String = userAgentFor(desktopMode.enabled)

internal fun Context.userAgentFor(desktop: Boolean): String {
    val defaultUA = WebSettings.getDefaultUserAgent(this)
    val resolved = LynCore.resolveUserAgent(defaultUA, desktop)
    if (resolved != null) return resolved
    val chromeVersion = Regex("Chrome/([\\d.]+)").find(defaultUA)?.groupValues?.get(1) ?: "134.0.0.0"
    if (desktop) {
        return "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$chromeVersion Safari/537.36"
    }
    val useGeneric = PreferenceManager.getDefaultSharedPreferences(this).getBoolean("custom_user_agent", true)
    return GenericUserAgent.mobileOrGeneric(defaultUA, useGeneric)
}

internal fun MainActivity.applyWebAccessibilityToAllTabs() {
    WebAccessibility.applyAll(this, tabManager.tabs.map { it.webView })
}

internal fun MainActivity.applyWebDarkModeToAllTabs() {
    applyWebThemeToAllTabs()
    tabManager.tabs.forEach { it.webView.reload() }
}

internal fun MainActivity.addAutoplayScript(tab: BrowserTab) {
    if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
    removeAutoplayScript(tab)
    if (!DataSaverMode.isActive(prefs, DataSaverMode.DISABLE_AUTOPLAY)) return
    autoplayScriptHandlers[tab.id] = PageScriptGuard.add(tab.webView, loadDataSaverJs("disable_autoplay.js"), setOf("*"))
}

internal fun MainActivity.removeAutoplayScript(tab: BrowserTab) {
    autoplayScriptHandlers.remove(tab.id)?.remove()
}

internal fun MainActivity.applyDataSaverSettings() {
    val disableAutoplay = DataSaverMode.isActive(prefs, DataSaverMode.DISABLE_AUTOPLAY)
    tabManager.tabs.forEach { tab ->
        val excepted = DataSaverSiteException.isExceptedUrl(this, tab.webView.url)
        tab.webView.settings.mediaPlaybackRequiresUserGesture = disableAutoplay && !excepted
        addAutoplayScript(tab)
        addSaveDataScript(tab)
        addDataSaverMediaScript(tab)
    }
    reloadActiveTabWithHeaders()
}

internal fun MainActivity.applyJavaScript() {
    val enabled = prefs.getBoolean("javascript_enabled", true)
    tabManager.tabs.forEach { it.webView.settings.javaScriptEnabled = enabled }
    tabManager.activeTab?.webView?.reload()
}

internal fun MainActivity.applyCookiePolicy() {
    val blockThirdParty = prefs.getBoolean("block_third_party_cookies", false)
    tabManager.tabs.forEach { tab ->
        val cookieManager = WebProfiles.cookieManagerFor(tab.webView)
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(tab.webView, tab.isIncognito || !blockThirdParty)
    }
    tabManager.activeTab?.webView?.reload()
}

internal fun MainActivity.applyAutofillSettings() {
    val enabled = prefs.getBoolean(OrbitAutofill.PREF_AUTOFILL_ENABLED, OrbitAutofill.DEFAULT_AUTOFILL_ENABLED)
    tabManager.tabs.forEach { OrbitAutofill.apply(it.webView, it.isIncognito, enabled) }
    OrbitAutofill.cancel(this)
}

internal fun Context.applyUserAgentMetadata(webView: WebView, desktop: Boolean) {
    if (!WebViewFeature.isFeatureSupported(WebViewFeature.USER_AGENT_METADATA)) return
    val defaultUA = WebSettings.getDefaultUserAgent(this)
    val actualUA = webView.settings.userAgentString ?: defaultUA
    val chromeVersion = Regex("Chrome/([\\d.]+)").find(actualUA)?.groupValues?.get(1) ?: "134.0.0.0"
    if (desktop) {
        val majorVersion = chromeVersion.substringBefore(".")
        val brands = listOf(
            UserAgentMetadata.BrandVersion.Builder()
                .setBrand("Chromium").setMajorVersion(majorVersion).setFullVersion(chromeVersion).build(),
            UserAgentMetadata.BrandVersion.Builder()
                .setBrand("Not-A.Brand").setMajorVersion("24").setFullVersion("24.0.0.0").build(),
            UserAgentMetadata.BrandVersion.Builder()
                .setBrand("Google Chrome").setMajorVersion(majorVersion).setFullVersion(chromeVersion).build()
        )
        WebSettingsCompat.setUserAgentMetadata(
            webView.settings,
            UserAgentMetadata.Builder()
                .setBrandVersionList(brands)
                .setMobile(false)
                .setPlatform("Windows")
                .build()
        )
    } else {
        val customUa = PreferenceManager.getDefaultSharedPreferences(this).getBoolean("custom_user_agent", true)
        WebSettingsCompat.setUserAgentMetadata(
            webView.settings,
            GenericUserAgent.metadata(
                actualUA,
                mobile = customUa || actualUA.contains("Mobile", ignoreCase = true)
            )
        )
    }
}

internal fun MainActivity.applyUserAgent() {
    tabManager.tabs.forEach { tab ->
        val desktop = tab.webView.appliedDesktopMode
        tab.webView.settings.userAgentString = tab.webView.customUserAgent ?: userAgentFor(desktop)
        applyUserAgentMetadata(tab.webView, tab.webView.desktopHintsFor(desktop))
    }
    tabManager.activeTab?.webView?.reload()
}

private val MOBILE_UA = Regex("Mobile|Android|iPhone|iPad|iPod", RegexOption.IGNORE_CASE)

internal fun OrbitWebView.desktopHintsFor(desktop: Boolean): Boolean {
    val custom = customUserAgent ?: return desktop
    return !MOBILE_UA.containsMatchIn(custom)
}

internal fun MainActivity.addDesktopScript(tab: BrowserTab) {
    if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
    removeDesktopScript(tab)
    desktopScriptHandlers[tab.id] = PageScriptGuard.add(tab.webView, loadJsAsset("desktop_mode.js"), setOf("*"))
}

internal fun MainActivity.removeDesktopScript(tab: BrowserTab) {
    desktopScriptHandlers.remove(tab.id)?.remove()
}

internal fun MainActivity.addMobileViewportScript(tab: BrowserTab) {
    if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
    removeMobileViewportScript(tab)
    mobileViewportScriptHandlers[tab.id] =
        PageScriptGuard.add(tab.webView, loadJsAsset("mobile_viewport.js"), setOf("*"))
}

internal fun MainActivity.removeMobileViewportScript(tab: BrowserTab) {
    mobileViewportScriptHandlers.remove(tab.id)?.remove()
}

internal fun Context.darkModeScript(nativeDarkening: Boolean = WebAppearance.hasNativeDarkening()): String =
    "window.__orbitNativeDarkening=$nativeDarkening;\n" + loadJsAsset("dark_mode.js")

internal fun MainActivity.addDarkModeScript(tab: BrowserTab) {
    val forced = shortcutOverridesFor(tab)?.darkMode
    if (forced != null) {
        syncDarkModeScript(tab, forced)
        return
    }
    val follow = resolveWebThemeFollow(tab.pendingUrl ?: tab.webView.url ?: tab.url, tab.isIncognito)
    syncDarkModeScript(tab, WebAppearance.darkensPages(prefs, follow))
}

internal fun MainActivity.syncDarkModeScript(tab: BrowserTab, dark: Boolean) {
    if (!dark) WebAppearance.removeDarkModeStyle(tab.webView)
    if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
    removeDarkModeScript(tab)
    if (!dark) return
    // The script itself detects pages that native darkening already handled, so it is safe to
    // keep as a fallback for pages that opt out of dark rendering.
    darkModeScriptHandlers[tab.id] =
        PageScriptGuard.add(tab.webView, darkModeScript(WebAppearance.hasNativeDarkening()), setOf("*"))
}

internal fun MainActivity.removeDarkModeScript(tab: BrowserTab) {
    darkModeScriptHandlers.remove(tab.id)?.remove()
}

internal fun MainActivity.applyDesktopModeToTab(tab: BrowserTab, desktop: Boolean = desktopMode.enabled) {
    tab.webView.settings.userAgentString = tab.webView.customUserAgent ?: userAgentFor(desktop)
    WebAppearance.applyViewportMode(tab.webView.settings)
    applyUserAgentMetadata(tab.webView, tab.webView.desktopHintsFor(desktop))
    if (desktop) {
        removeMobileViewportScript(tab)
        addDesktopScript(tab)
    } else {
        addMobileViewportScript(tab)
        removeDesktopScript(tab)
    }
    tab.webView.appliedDesktopMode = desktop
}

internal fun MainActivity.syncDesktopModeForUrl(url: String): Boolean {
    val tab = tabManager.activeTab
    if (DesktopMode.webHostOf(url) == null) {
        val wasDesktop = tab?.webView?.appliedDesktopMode == true
        desktopMode.leaveSite()
        if (wasDesktop) tab?.let { applyDesktopModeToTab(it, desktop = false) }
        return wasDesktop
    }
    desktopMode.settleFor(url, tab?.isIncognito == true)
    val needsApply = tab != null && tab.webView.appliedDesktopMode != desktopMode.enabled
    if (needsApply) tab?.let { applyDesktopModeToTab(it) }
    return needsApply
}

internal fun MainActivity.onDesktopPageStarted(url: String) {
    if (DesktopMode.webHostOf(url) == null) {
        if (syncDesktopModeForUrl(url)) tabManager.activeTab?.webView?.reload()
        return
    }
    if (desktopMode.releaseReload(url)) return
    if (!syncDesktopModeForUrl(url)) return
    val wv = tabManager.activeTab?.webView ?: return
    val headers = buildDesktopHeaders(wv.desktopHintsFor(wv.appliedDesktopMode))
    if (headers == null) {
        wv.reload()
        return
    }
    desktopMode.holdReload(url)
    wv.loadUrl(url, headers)
}

internal fun MainActivity.toggleDesktopMode() {
    val tab = tabManager.activeTab ?: return
    val url = tab.webView.url ?: return
    // The new tab page has no site to remember; desktop mode is per-site.
    if (DesktopMode.webHostOf(url) == null) return
    desktopMode.toggle(url, tab.isIncognito)
    applyDesktopModeToTab(tab)
    reloadActiveTabWithHeaders()
}

internal fun MainActivity.addUserScripts(tab: BrowserTab) {
    if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
    removeUserScripts(tab)
    val script = UserScriptEngine.buildCombinedScript(this) ?: return
    userScriptHandlers[tab.id] = WebViewCompat.addDocumentStartJavaScript(tab.webView, script, setOf("*"))
}

internal fun MainActivity.removeUserScripts(tab: BrowserTab) {
    userScriptHandlers.remove(tab.id)?.remove()
}

internal fun MainActivity.applyUserScripts() {
    tabManager.tabs.forEach { addUserScripts(it) }
    tabManager.activeTab?.webView?.reload()
}

internal fun MainActivity.getHomepageUrl(incognito: Boolean = tabManager.activeTab?.isIncognito == true): String {
    val homepage = prefs.getString(PREF_HOMEPAGE, HOMEPAGE_CLINT)
    return when (homepage) {
        HOMEPAGE_SEARCH_ENGINE -> getSearchEngineHomeUrl(incognito)
        HOMEPAGE_CUSTOM -> normalizeCustomHomepageUrl(
            prefs.getString(PREF_HOMEPAGE_CUSTOM_URL, "") ?: ""
        ) ?: CLINT_HOME_URL
        else -> CLINT_HOME_URL
    }
}

internal fun MainActivity.getSearchEngineHomeUrl(incognito: Boolean = tabManager.activeTab?.isIncognito == true): String =
    searchHomeUrlFor(prefs, searchEngineFor(prefs, incognito))

internal fun MainActivity.getSearchQueryUrl(
    query: String,
    incognito: Boolean = tabManager.activeTab?.isIncognito == true,
    engine: String = searchEngineFor(prefs, incognito)
): String = searchQueryUrlFor(prefs, engine, Uri.encode(query))

internal fun MainActivity.prepareCacheForNavigation(tab: BrowserTab, url: String?) {
    DataSaverCacheMode.prepare(applicationContext, prefs, tab.webView, url, tab.isIncognito)
}
