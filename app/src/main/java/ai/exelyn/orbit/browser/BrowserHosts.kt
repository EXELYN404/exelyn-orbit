package ai.exelyn.orbit.browser

import androidx.lifecycle.Lifecycle
import ai.exelyn.orbit.browser.delegates.applyDataSaverSettings
import ai.exelyn.orbit.browser.delegates.onBackgroundPlaybackCommand
import ai.exelyn.orbit.browser.delegates.onNetworkChanged
import ai.exelyn.orbit.browser.delegates.onTranslationOffered
import ai.exelyn.orbit.browser.media.BackgroundPlayback
import ai.exelyn.orbit.browser.network.NetworkSwitchMonitor
import ai.exelyn.orbit.browser.webview.OrbitWebView
import ai.exelyn.orbit.downloads.OrbitDownloadManager
import ai.exelyn.orbit.settings.datasaver.DataSaverMode
import ai.exelyn.orbit.translation.OrbitTranslations
import java.util.concurrent.CopyOnWriteArrayList

internal object BrowserHosts {

    private val hosts = CopyOnWriteArrayList<MainActivity>()

    fun register(host: MainActivity) {
        hosts.remove(host)
        hosts.add(host)
        if (hosts.size == 1) attachHooks()
    }

    fun bringToFront(host: MainActivity) {
        if (hosts.remove(host)) hosts.add(host)
    }

    fun unregister(host: MainActivity) {
        if (hosts.remove(host) && hosts.isEmpty()) detachHooks()
    }

    fun usesProfile(profileId: String): Boolean =
        hosts.any { host -> host.tabManager.tabs.any { !it.isIncognito && it.profileId == profileId } }

    fun hasWebApps(): Boolean = hosts.any { it.isWebApp }

    private fun hostOfTab(tabId: String): MainActivity? =
        hosts.firstOrNull { host -> host.tabManager.find(tabId) != null }

    private fun hostOf(view: OrbitWebView): MainActivity? =
        hosts.firstOrNull { host -> host.tabManager.tabs.any { it.webView === view } }

    private fun attachHooks() {
        DataSaverMode.onActiveChanged = { hosts.forEach { it.applyDataSaverSettings() } }
        OrbitDownloadManager.incognitoSource = {
            hosts.any { it.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) && it.tabManager.activeTab?.isIncognito == true }
        }
        OrbitTranslations.offerHandler = { view ->
            hostOf(view)?.let { host -> host.runOnUiThread { host.onTranslationOffered(view) } }
        }
        NetworkSwitchMonitor.listener = { change -> hosts.forEach { it.onNetworkChanged(change) } }
        BackgroundPlayback.commandHandler = { command ->
            val host = BackgroundPlayback.session.value?.tabId?.let(::hostOfTab)
            if (host == null) BackgroundPlayback.clear() else host.runOnUiThread { host.onBackgroundPlaybackCommand(command) }
        }
        BackgroundPlayback.contentIntentResolver = { tabId -> hostOfTab(tabId)?.tabIntent(tabId) }
    }

    private fun detachHooks() {
        DataSaverMode.onActiveChanged = null
        OrbitDownloadManager.incognitoSource = null
        OrbitTranslations.offerHandler = null
        NetworkSwitchMonitor.listener = null
        BackgroundPlayback.commandHandler = null
        BackgroundPlayback.contentIntentResolver = null
    }
}
