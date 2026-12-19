package ai.exelyn.orbit.browser.delegates

import android.graphics.Bitmap
import ai.exelyn.orbit.R
import ai.exelyn.orbit.browser.MainActivity
import ai.exelyn.orbit.browser.home.HomeEditRequest
import ai.exelyn.orbit.browser.home.HomeSiteTile
import ai.exelyn.orbit.browser.home.HomeTileStore
import ai.exelyn.orbit.browser.home.isOrbitHomeUrl
import ai.exelyn.orbit.browser.home.newHomeTileId
import ai.exelyn.orbit.browser.home.readHomepageLayout
import ai.exelyn.orbit.profiles.WebProfiles
import ai.exelyn.orbit.ui.showOrbitSnackbar

internal fun MainActivity.openCreateFavorite() {
    val tab = tabManager.activeTab ?: return
    val url = tab.webView.url
    if (url.isNullOrEmpty() || isOrbitHomeUrl(url)) return
    val title = tab.title.trim().takeIf { it.isNotEmpty() && it != url }.orEmpty()
    uiState.favoriteRequest = HomeEditRequest(null, url, title)
}

internal fun MainActivity.saveFavorite(url: String, title: String, icon: Bitmap?) {
    val profileId = uiState.activeTabId?.let { WebProfiles.profileOfTab(it) } ?: WebProfiles.DEFAULT_ID
    val tileProfile = if (readHomepageLayout(this, prefs, profileId).separateTiles) profileId else null
    val appContext = applicationContext
    val site = HomeSiteTile(newHomeTileId(), url, title, icon != null)
    Thread {
        val tiles = HomeTileStore.load(appContext, tileProfile)
        HomeTileStore.saveAsync(appContext, tiles + site, icon?.let { site.id to it }, tileProfile) {
            if (!isFinishing && !isDestroyed) showOrbitSnackbar(message = getString(R.string.home_favorite_added))
        }
    }.start()
}
