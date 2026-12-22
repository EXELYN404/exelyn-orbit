package ai.exelyn.orbit.browser.delegates
import ai.exelyn.orbit.browser.find.findSuggestionFor
import ai.exelyn.orbit.browser.lyn.LynCore
import ai.exelyn.orbit.browser.home.isOrbitHomeUrl
import ai.exelyn.orbit.browser.webview.WebAppearance
import ai.exelyn.orbit.browser.*
import ai.exelyn.orbit.browser.suggestions.PREF_SUGGESTIONS_SHOW_BOOKMARKS
import ai.exelyn.orbit.browser.suggestions.PREF_SUGGESTIONS_SHOW_HISTORY
import ai.exelyn.orbit.browser.suggestions.PREF_SUGGESTIONS_HISTORY_LIMIT
import ai.exelyn.orbit.browser.suggestions.PREF_SUGGESTIONS_BOOKMARK_LIMIT
import ai.exelyn.orbit.browser.suggestions.PREF_SUGGESTIONS_SHOW_TABS
import ai.exelyn.orbit.browser.suggestions.SUGGESTIONS_HISTORY_LIMIT_DEFAULT
import ai.exelyn.orbit.browser.suggestions.SUGGESTIONS_BOOKMARK_LIMIT_DEFAULT
import ai.exelyn.orbit.browser.suggestions.SuggestionFetcher
import ai.exelyn.orbit.settings.datasaver.DataSaverMode
import android.content.Context
import android.Manifest
import android.widget.Toast
import ai.exelyn.orbit.R
import ai.exelyn.orbit.bookmarks.Bookmark
import ai.exelyn.orbit.bookmarks.BookmarkManager
import ai.exelyn.orbit.history.HistoryItem
import ai.exelyn.orbit.history.SearchHistoryManager
import ai.exelyn.orbit.userscripts.maybeShowUserScriptInstallPrompt
import ai.exelyn.orbit.ui.theme.AppearancePrefs
import ai.exelyn.orbit.util.get
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.HandlerThread
import android.speech.RecognizerIntent
import android.view.inputmethod.InputMethodManager
import android.webkit.WebView
import ai.exelyn.orbit.bookmarks.buildFolderTree
import ai.exelyn.orbit.browser.searchSuggestionsApiFor
import ai.exelyn.orbit.browser.toolbar.ToolbarCustomizationStore
import ai.exelyn.orbit.browser.toolbar.ToolbarPrefs
import ai.exelyn.orbit.customtheme.resolveThemeChrome
import ai.exelyn.orbit.parental.ParentalControls
import ai.exelyn.orbit.privacy.BrowsingDataCleaner
import ai.exelyn.orbit.privacy.IncognitoNotification
import ai.exelyn.orbit.tabs.TabThumbnailCache
import ai.exelyn.orbit.ui.listscreen.ConfirmDialogConfig
import ai.exelyn.orbit.ui.theme.ThemeMode
import ai.exelyn.orbit.util.PREF_STRIP_URL_SCHEME
import ai.exelyn.orbit.mediacapture.MediaCapturePrefs

private const val SUGGESTION_TAB_LIMIT = 3

internal fun MainActivity.applyAddressBarPosition() {
    uiState.addressBarPosition = when (prefs[ToolbarPrefs.ADDRESS_BAR_POSITION]) {
        "top" -> AddressBarPosition.TOP
        "bottom" -> AddressBarPosition.BOTTOM
        else -> AddressBarPosition.SPLIT
    }
    remeasureBars()
}

internal fun MainActivity.setupAddressBar() {
    suggestionFetcher = SuggestionFetcher()
    val bgThread = HandlerThread("OrbitSuggestions").also { it.start() }
    suggestionsBgThread = bgThread
    suggestionsBgHandler = Handler(bgThread.looper)
}

private fun suggestionHost(url: String): String =
    runCatching { Uri.parse(url).host.orEmpty().removePrefix("www.") }.getOrDefault("")

private fun isWebAddress(text: String): Boolean = text.startsWith("http://") || text.startsWith("https://")

private fun cleanHistory(history: List<HistoryItem>, query: String, limit: Int): List<HistoryItem> {
    val typed = query.trim()
    val seen = mutableSetOf<String>()
    return history.filter {
        val web = isWebAddress(it.query)
        if (!web && typed.isNotEmpty() && it.query.trim().equals(typed, ignoreCase = true)) return@filter false
        val key = if (web && it.title.isNotBlank()) "${it.title.trim().lowercase()}|${suggestionHost(it.query)}" else it.query.lowercase()
        seen.add(key)
    }.take(limit)
}

private fun matchingTabs(tabs: List<SuggestionItem>, query: String): List<SuggestionItem> {
    val typed = query.trim()
    if (typed.isEmpty()) return emptyList()
    return tabs.filter {
        it.displayText.contains(typed, ignoreCase = true) || it.query.removePrefix("https://").removePrefix("http://").contains(typed, ignoreCase = true)
    }.take(SUGGESTION_TAB_LIMIT)
}

private fun combineSuggestions(
    tabs: List<SuggestionItem>,
    bookmarks: List<Bookmark>,
    history: List<HistoryItem>,
    suggestions: List<String>
): List<SuggestionItem> {
    val seenUrls = mutableSetOf<String>()
    val items = mutableListOf<SuggestionItem>()
    tabs.forEach {
        if (seenUrls.add(it.query)) items.add(it)
    }
    bookmarks.forEach {
        if (seenUrls.add(it.url)) items.add(SuggestionItem(it.url, it.title.ifBlank { it.url }, SuggestionType.BOOKMARK))
    }
    history.forEach {
        if (seenUrls.add(it.query)) {
            items.add(SuggestionItem(it.query, it.title.ifBlank { it.query }, SuggestionType.HISTORY))
        }
    }
    val seenQueries = items.filter { !isWebAddress(it.query) }.mapTo(mutableSetOf()) { it.query.trim().lowercase() }
    suggestions.forEach {
        if (seenUrls.add(it) && seenQueries.add(it.trim().lowercase())) {
            items.add(SuggestionItem(it, it, SuggestionType.SUGGESTION))
        }
    }
    return items
}

internal fun MainActivity.openSearchOverlay(isBottom: Boolean) {
    uiState.find.voicePending = false
    uiState.searchOverlayIsBottom = isBottom
    val current = tabManager.activeTab?.webView?.url?.takeUnless { isOrbitHomeUrl(it) } ?: ""
    uiState.searchOverlayOpen = true
    onSearchQueryChanged(current)
}

internal fun MainActivity.clipboardHasText(): Boolean {
    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    if (!clipboard.hasPrimaryClip()) return false
    val description = clipboard.primaryClipDescription ?: return false
    return description.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN) ||
        description.hasMimeType(ClipDescription.MIMETYPE_TEXT_HTML) ||
        description.hasMimeType(ClipDescription.MIMETYPE_TEXT_URILIST)
}

internal fun MainActivity.clipboardText(): String? {
    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val clip = clipboard.primaryClip ?: return null
    if (clip.itemCount == 0) return null
    return clip.getItemAt(0).coerceToText(this)?.toString()
        ?.replace(Regex("\\s*[\\r\\n]+\\s*"), " ")
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
}

internal fun MainActivity.pasteIntoSearch(isBottom: Boolean) {
    val text = clipboardText() ?: return
    uiState.searchOverlayIsBottom = isBottom
    uiState.searchOverlayOpen = true
    onSearchQueryChanged(text)
}

internal fun MainActivity.pasteAndGo(isBottom: Boolean) {
    val text = clipboardText() ?: return
    uiState.searchOverlayIsBottom = isBottom
    onSearchSubmitted(text)
}

internal fun MainActivity.closeSearchOverlay() {
    uiState.searchOverlayOpen = false
    suggestionFetcher?.cancel()
    lastOnlineSuggestions = emptyList()
    uiState.suggestions = emptyList()
    updateAddressBar(tabManager.activeTab?.url ?: "")
}

internal fun MainActivity.onSearchQueryChanged(query: String) {
    uiState.searchQuery = query
    val bgHandler = suggestionsBgHandler ?: return
    val activeTab = tabManager.activeTab
    val openTabs = if (prefs.getBoolean(PREF_SUGGESTIONS_SHOW_TABS, true)) {
        tabManager.tabs
            .filter { it !== activeTab && it.isIncognito == activeTab?.isIncognito && !tabManager.isGhostTab(it) && isWebAddress(it.url) }
            .map { SuggestionItem(it.url, it.title.ifBlank { it.url }, SuggestionType.TAB, it.id) }
    } else emptyList()
    val findItems = findSuggestionFor(query)
    bgHandler.removeCallbacksAndMessages(null)
    bgHandler.post {
        val isIncognito = activeTab?.isIncognito == true
        val incognitoHistoryAllowed = prefs.getBoolean("incognito_search_history_enabled", false)
        val historyAllowed = prefs.getBoolean(PREF_SUGGESTIONS_SHOW_HISTORY, true) && (!isIncognito || incognitoHistoryAllowed)
        val bookmarksAllowed = prefs.getBoolean(PREF_SUGGESTIONS_SHOW_BOOKMARKS, true)
        val historyLimit = prefs.getInt(PREF_SUGGESTIONS_HISTORY_LIMIT, SUGGESTIONS_HISTORY_LIMIT_DEFAULT)
        val bookmarkLimit = prefs.getInt(PREF_SUGGESTIONS_BOOKMARK_LIMIT, SUGGESTIONS_BOOKMARK_LIMIT_DEFAULT)
        if (query.isBlank()) {
            suggestionFetcher?.cancel()
            val history = if (historyAllowed) cleanHistory(SearchHistoryManager.getRecent(this), query, historyLimit) else emptyList()
            val bookmarks = if (bookmarksAllowed) BookmarkManager.getAll(this).take(bookmarkLimit) else emptyList()
            runOnUiThread {
                lastOnlineSuggestions = emptyList()
                uiState.suggestions = combineSuggestions(emptyList(), bookmarks, history, emptyList())
            }
            return@post
        }
        val suggestionsApi = searchSuggestionsApiFor(prefs, isIncognito)
        val onlineBlocked = suggestionsApi == "off" || DataSaverMode.isActive(prefs, DataSaverMode.DISABLE_SUGGESTIONS)
        if (onlineBlocked) suggestionFetcher?.cancel()
        val history = if (historyAllowed) cleanHistory(SearchHistoryManager.search(this, query), query, historyLimit) else emptyList()
        val bookmarks = if (bookmarksAllowed) BookmarkManager.search(this, query).take(bookmarkLimit) else emptyList()
        val tabs = matchingTabs(openTabs, query)
        runOnUiThread {
            if (onlineBlocked) lastOnlineSuggestions = emptyList()
            uiState.suggestions = findItems + combineSuggestions(tabs, bookmarks, history, lastOnlineSuggestions)
        }
        if (onlineBlocked) return@post
        val customSuggestionsUrl = if (isCustomEngineKey(suggestionsApi)) {
            suggestionsQueryUrlFor(prefs, suggestionsApi, Uri.encode(query))
        } else null
        suggestionFetcher?.fetch(query, suggestionsApi, customSuggestionsUrl) { suggestions ->
            runOnUiThread {
                lastOnlineSuggestions = suggestions
                uiState.suggestions = findItems + combineSuggestions(tabs, bookmarks, history, suggestions)
            }
        }
    }
}

internal fun MainActivity.onSuggestionHistoryDelete(query: String) {
    ParentalControls.gate(
        context = this,
        area = ParentalControls.AREA_HISTORY,
        title = getString(R.string.parental_history_title),
        message = getString(R.string.parental_history_message),
        positiveLabel = getString(R.string.history_delete_selected),
        show = { uiState.parentalGate = it },
        action = { deleteSuggestionHistory(query) }
    )
}

private fun MainActivity.deleteSuggestionHistory(query: String) {
    val bgHandler = suggestionsBgHandler ?: return
    bgHandler.post {
        SearchHistoryManager.delete(this, query)
        runOnUiThread { if (uiState.searchOverlayOpen) onSearchQueryChanged(uiState.searchQuery) }
    }
}

internal fun MainActivity.onSuggestionTabChosen(tabId: String) {
    closeSearchOverlay()
    focusTabById(tabId)
}

internal fun MainActivity.onSearchSubmitted(input: String, engine: String? = null) {
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return
    val target = if (engine != null && formatUrl(trimmed) == getSearchQueryUrl(trimmed)) getSearchQueryUrl(trimmed, engine = engine) else trimmed
    val formatted = formatUrl(target)
    setAddressBarText(formatted, isBottom = uiState.searchOverlayIsBottom)
    uiState.searchOverlayOpen = false
    suggestionFetcher?.cancel()
    lastOnlineSuggestions = emptyList()
    uiState.suggestions = emptyList()
    if (tabManager.activeTab?.isIncognito != true) {
        Thread { SearchHistoryManager.add(this, trimmed) }.start()
    }
    loadUrl(target)
}

internal fun MainActivity.onSuggestionChosen(query: String) {
    val formatted = formatUrl(query)
    setAddressBarText(formatted, isBottom = uiState.searchOverlayIsBottom)
    uiState.searchOverlayOpen = false
    suggestionFetcher?.cancel()
    lastOnlineSuggestions = emptyList()
    uiState.suggestions = emptyList()
    if (tabManager.activeTab?.isIncognito != true) {
        SearchHistoryManager.add(this, query)
    }
    loadUrl(query)
}

private fun MainActivity.setAddressBarText(formatted: String, isBottom: Boolean) {
    val secure = LynCore.isSecureUrl(formatted) ?: formatted.startsWith("https://")
    if (isBottom) {
        uiState.addressBarTextBottom = formatted
        uiState.addressBarSecureBottom = secure
    } else {
        uiState.addressBarTextTop = formatted
        uiState.addressBarSecureTop = secure
    }
}

internal fun MainActivity.navGoBack() {
    val tab = tabManager.activeTab ?: return
    if (tab.webView.canGoBack()) tab.webView.goBack() else returnHomeOnBack(tab)
}
internal fun MainActivity.navGoForward() { tabManager.activeTab?.webView?.let { if (it.canGoForward()) it.goForward() } }
internal fun MainActivity.navGoHome() { loadUrl(getHomepageUrl()) }
internal fun MainActivity.navRefreshOrStop() {
    tabManager.activeTab?.webView?.let { wv ->
        if (wv.pageState.isLoading) { wv.stopLoading(); onPageFinished(wv.url ?: "") } else { wv.reload() }
    }
}
internal fun MainActivity.navToggleBookmark() {
    val url = tabManager.activeTab?.webView?.url?.takeUnless { isOrbitHomeUrl(it) } ?: return
    val title = tabManager.activeTab?.title ?: url
    if (BookmarkManager.isBookmarked(this, url)) {
        BookmarkManager.remove(this, url)
        updateBookmarkIcon()
    } else {
        uiState.pendingBookmarkUrl = url
        uiState.pendingBookmarkTitle = title
        Thread {
            val tree = buildFolderTree(BookmarkManager.getAllFoldersFlat(this))
            runOnUiThread {
                uiState.bookmarkFolderTree = tree
                uiState.bookmarkFolderDialogOpen = true
            }
        }.start()
    }
}

internal fun MainActivity.confirmPendingBookmark(folderId: Long?) {
    val url = uiState.pendingBookmarkUrl
    val title = uiState.pendingBookmarkTitle
    uiState.bookmarkFolderDialogOpen = false
    if (url.isEmpty()) return
    Thread {
        BookmarkManager.add(this, Bookmark(url = url, title = title, folderId = folderId))
        runOnUiThread { updateBookmarkIcon() }
    }.start()
}

internal fun MainActivity.dismissBookmarkFolderDialog() {
    uiState.bookmarkFolderDialogOpen = false
}

internal fun MainActivity.loadUrl(input: String) {
    val url = formatUrl(input)
    val wv = tabManager.activeTab?.webView ?: return
    tabManager.activeTab?.url = url
    syncDesktopModeForUrl(url)
    syncWebThemeForUrl(url)
    uiState.isHomePage = isOrbitHomeUrl(url)
    val headers = buildRequestHeaders(url, wv.desktopHintsFor(wv.appliedDesktopMode))
    tabManager.activeTab?.let { prepareCacheForNavigation(it, url) }
    if (headers != null) wv.loadUrl(url, headers) else wv.loadUrl(url)
    hideKeyboardOnly()
}

internal fun MainActivity.formatUrl(input: String): String {
    val t = input.trim()
    if (t.isEmpty()) return getSearchQueryUrl(t)
    return LynCore.normalizeUrl(t, getSearchQueryUrl(t)) ?: legacyFormatUrl(t)
}

// Kept as the fallback when the Lyn core library is unavailable.
private fun MainActivity.legacyFormatUrl(t: String): String {
    return when {
        t.startsWith("http://") || t.startsWith("https://") -> t
        t.contains(".") && !t.contains(" ") -> {
            val host = t.substringBefore("/").substringBefore(":")
            val isIpAddress = host.matches(Regex("""^(\d{1,3}\.){3}\d{1,3}$"""))
            if (isIpAddress) "http://$t" else "https://$t"
        }
        else -> getSearchQueryUrl(t)
    }
}

internal fun MainActivity.updateAddressBar(url: String) {
    val isHome = isOrbitHomeUrl(url)
    uiState.isHomePage = isHome
    if (uiState.searchOverlayOpen) return
    val shown = if (isHome) "" else url
    val secure = shown.startsWith("https://")
    uiState.addressBarTextTop = shown
    uiState.addressBarSecureTop = secure
    uiState.addressBarTextBottom = shown
    uiState.addressBarSecureBottom = secure
}

internal fun MainActivity.onTabUrlUpdated(webView: WebView, url: String) {
    tabManager.tabs.find { it.webView === webView }?.url = url
    if (tabManager.activeTab?.webView === webView && !uiState.searchOverlayOpen) {
        updateAddressBar(url)
    }
    if (uiState.tabStrip != null) refreshTabStrip()
    maybeOfferMegaDownload(webView, url)
}

internal fun MainActivity.onPageStarted(url: String) {
    if (this.maybeShowUserScriptInstallPrompt(url)) return
    swipeRefreshView.isRefreshing = false
    updateAddressBar(url)
    if (hasWebBottomNav) {
        hasWebBottomNav = false
        showBars(animated = true)
    }

    tabManager.activeTab?.let { tab ->
        onQuiverGuardPageStarted(tab, url)
        applyDataSaverSiteState(tab, url)
    }
    syncWebThemeForUrl(url)

    onDesktopPageStarted(url)
}

internal fun MainActivity.onPageFinished(url: String) {
    swipeRefreshView.isRefreshing = false
    updateAddressBar(url)
    tabManager.activeTab?.let { tab ->
        val wv = tab.webView
        injectScrollTracker(wv)
        injectBottomNavDetector(wv)
        injectCanvasTouchDetector(wv)
        val forcedDark = shortcutOverridesFor(tab)?.darkMode
        val dark = forcedDark ?: WebAppearance.darkensPages(prefs, resolveWebThemeFollow(url, tab.isIncognito))
        if (dark) wv.evaluateJavascript(darkModeScript(), null)
    }
    nestedScrollActive = false
    canvasTouchActive = false
    updateBookmarkIcon()

    tabManager.activeTab?.let { tab ->
        onQuiverGuardPageFinished(tab, url)
        TabThumbnailCache.capture(tab.id, tab.webView, tab.isIncognito)
    }

    val activeTab = tabManager.activeTab
    if (activeTab?.isIncognito != true && url.startsWith("http") && !isOrbitHomeUrl(url) && !SearchHistoryManager.isSearchEngineUrl(applicationContext, url)) {
        val title = activeTab?.webView?.title ?: ""
        Thread {
            SearchHistoryManager.add(applicationContext, url, title)
            if (BookmarkManager.isBookmarked(applicationContext, url)) {
                BookmarkManager.updateLastVisit(applicationContext, url)
            }
        }.start()
    }
}

internal fun MainActivity.updateBookmarkIcon() {
    val url = tabManager.activeTab?.webView?.url?.takeUnless { isOrbitHomeUrl(it) } ?: ""
    uiState.hasActiveUrl = url.isNotEmpty()
    uiState.isBookmarked = url.isNotEmpty() && BookmarkManager.isBookmarked(this, url)
}

internal fun MainActivity.updateTabCount() {
    val count = tabManager.previews().size
    uiState.tabCountText = if (count > 99) ":D" else count.toString()
    BrowsingDataCleaner.openTabCount = count
    IncognitoNotification.sync(this, tabManager.tabs.any { it.isIncognito })
    refreshTabGroupBar()
    refreshTabStrip()
}

internal fun MainActivity.updateIncognitoState(isIncognito: Boolean) {

    uiState.isIncognito = isIncognito
}

internal fun MainActivity.updateMediaCaptureEnabledState() {
    uiState.isMediaCaptureEnabled = prefs[MediaCapturePrefs.ENABLED]
}

internal fun MainActivity.updateToolbarLayout() {
    val layout = ToolbarCustomizationStore.read(prefs)
    val current = uiState.toolbarLayout
    uiState.toolbarLayout = layout.copy(
        compact = current.compact,
        showLabels = current.showLabels,
        showInBottomPosition = current.showInBottomPosition
    )
}

internal fun MainActivity.updateHomeButtonState() {
    uiState.showHomeButton = prefs.getBoolean("show_home_button", true)
    uiState.homeButtonOnRight = prefs.getBoolean("home_button_right", false)
}

internal fun MainActivity.updateStripUrlSchemeState() {
    uiState.stripUrlScheme = prefs.getBoolean(PREF_STRIP_URL_SCHEME, true)
}

internal fun MainActivity.updateSwipeRefreshColors(isIncognito: Boolean) {
    val chrome = resolveThemeChrome(
        this,
        if (ThemeMode.isLight(prefs[AppearancePrefs.THEME])) "light" else "dark",
        prefs[AppearancePrefs.ACCENT],
        prefs[AppearancePrefs.INTENSITY]
    )
    swipeRefreshView.setProgressBackgroundColorSchemeColor(chrome.cardBackground)
    swipeRefreshView.setColorSchemeColors(chrome.primary)
}

private fun MainActivity.hideKeyboardOnly() {
    if (uiState.searchOverlayOpen) closeSearchOverlay()
    val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
    imm.hideSoftInputFromWindow(window.decorView.windowToken, 0)
}

internal fun MainActivity.handleVoiceSearchTap() {
    if (isSystemPermissionGranted(Manifest.permission.RECORD_AUDIO)) {
        launchVoiceSearch()
    } else {
        uiState.confirmDialogConfig = ConfirmDialogConfig(
            title = getString(R.string.voice_search_permission_title),
            message = getString(R.string.voice_search_permission_message),
            positiveLabel = getString(R.string.action_ok),
            onPositive = { requestSystemPermission(Manifest.permission.RECORD_AUDIO) { granted -> if (granted) launchVoiceSearch() } },
            negativeLabel = getString(R.string.action_cancel)
        )
    }
}

internal fun MainActivity.launchVoiceSearch() {
    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
            RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH)
    }
    runCatching { voiceSearchLauncher.launch(intent) }.onFailure {
        Toast.makeText(this, getString(R.string.voice_search_not_available), Toast.LENGTH_SHORT).show()
    }
}
