package ai.exelyn.orbit.profiles

import android.content.Context
import ai.exelyn.orbit.bookmarks.BookmarkManager
import ai.exelyn.orbit.downloads.OrbitDownloadManager
import ai.exelyn.orbit.history.SearchHistoryManager
import ai.exelyn.orbit.settings.sitepermissions.SitePermissionManager
import ai.exelyn.orbit.shortcuts.ShortcutStore
import ai.exelyn.orbit.tabs.TabSessionManager

object ProfileWiper {

    fun eraseData(context: Context, profileId: String, keepDownloads: Boolean, synchronous: Boolean = false) {
        if (profileId == WebProfiles.DEFAULT_ID) return
        val app = context.applicationContext
        WebProfiles.clearData(profileId)
        WebProfiles.deleteProfileData(profileId)
        if (synchronous) TabSessionManager.removeProfile(app, profileId)
        val work = {
            if (!synchronous) TabSessionManager.removeProfile(app, profileId)
            ShortcutStore.clearProfile(app, profileId)
            BookmarkManager.removeProfile(app, profileId)
            SearchHistoryManager.removeProfile(app, profileId)
            SitePermissionManager.removeProfile(app, profileId)
            if (keepDownloads) OrbitDownloadManager.reassignProfile(app, profileId)
            else OrbitDownloadManager.removeProfileDownloads(app, profileId)
        }
        if (synchronous) work() else Thread { work() }.start()
    }

    fun purgeTemporary(context: Context, synchronous: Boolean) {
        ProfileRepository.all(context).filter { it.temporary }.forEach {
            eraseData(context, it.id, keepDownloads = false, synchronous = synchronous)
        }
    }
}
