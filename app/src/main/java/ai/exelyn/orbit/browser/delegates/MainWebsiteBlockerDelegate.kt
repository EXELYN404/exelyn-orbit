package ai.exelyn.orbit.browser.delegates

import ai.exelyn.orbit.blocker.blockedpage.WebsiteBlockedRequest
import ai.exelyn.orbit.blocker.WebsiteBlocker
import ai.exelyn.orbit.blocker.takeWebsiteBlockerListsChangedNotice
import ai.exelyn.orbit.browser.MainActivity

internal fun MainActivity.initializeWebsiteBlockerEngine() {
    WebsiteBlocker(this).upgradeStorage()
    WebsiteBlocker.activate(this)
    if (!isWebApp && uiState.confirmDialogConfig == null) {
        uiState.confirmDialogConfig = takeWebsiteBlockerListsChangedNotice()
    }
}

internal fun MainActivity.onWebsiteBlocked(blockedUrl: String, previousUrl: String, tabId: String) {
    if (tabManager.activeTab?.id != tabId) return
    uiState.websiteBlockedRequest = WebsiteBlockedRequest(
        blockedUrl = blockedUrl,
        previousUrl = previousUrl,
        tabId = tabId
    )
}

internal fun MainActivity.dismissWebsiteBlockedOverlay() {
    val request = uiState.websiteBlockedRequest ?: return
    uiState.websiteBlockedRequest = null
    val tab = tabManager.tabs.find { it.id == request.tabId } ?: return
    if (tab.webView.canGoBack()) {
        tab.webView.goBack()
    } else {
        tab.webView.loadUrl(getHomepageUrl(tab.isIncognito))
    }
}
