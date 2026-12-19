package ai.exelyn.orbit.browser.delegates

import android.widget.Toast
import ai.exelyn.orbit.R
import ai.exelyn.orbit.browser.MainActivity
import ai.exelyn.orbit.browser.dialogs.RefreshLinkDialogRequest
import ai.exelyn.orbit.browser.refreshlink.RefreshLinkSession
import ai.exelyn.orbit.browser.refreshlink.RefreshLinkTarget

internal fun MainActivity.startRefreshLinkSession(target: RefreshLinkTarget) {
    if (refreshLinkSession != null) discardRefreshLinkTabs()
    refreshLinkSession = RefreshLinkSession(target, tabManager.activeIndex)
    openRefreshLinkTab(target.startUrl(getHomepageUrl(false)))
}

internal fun MainActivity.endRefreshLinkSession() {
    if (refreshLinkSession == null) return
    discardRefreshLinkTabs()
    refreshLinkSession = null
}

internal fun MainActivity.refreshLinkTargetFor(downloadUrl: String, pageUrl: String): RefreshLinkTarget? {
    if (tabManager.activeTab?.isRefreshLinkTab != true) return null
    return refreshLinkSession?.target?.takeIf { it.isRelated(downloadUrl, pageUrl) }
}

internal fun MainActivity.offerRefreshLinkUpdate(target: RefreshLinkTarget, onUpdate: () -> Unit, onAddNew: () -> Unit) {
    uiState.refreshLinkDialogRequest = RefreshLinkDialogRequest(
        existingFilename = target.filename,
        onUpdateExisting = {
            onUpdate()
            Toast.makeText(this, getString(R.string.refresh_link_updated_toast, target.filename), Toast.LENGTH_SHORT).show()
            refreshLinkSession = null
        },
        onAddNew = onAddNew
    )
}

private fun MainActivity.discardRefreshLinkTabs() {
    val previousIndex = refreshLinkSession?.previousTabIndex ?: -1
    discardTabs(tabManager.tabs.filter { it.isRefreshLinkTab })
    if (tabManager.tabs.isEmpty()) {
        openNewTab(isIncognito = false, url = getHomepageUrl(false))
        return
    }
    activateTab(if (previousIndex in tabManager.tabs.indices) previousIndex else tabManager.tabs.lastIndex)
}
