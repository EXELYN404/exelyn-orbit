package ai.exelyn.orbit.blocker

import android.content.Context
import androidx.preference.PreferenceManager
import ai.exelyn.orbit.R
import ai.exelyn.orbit.ui.listscreen.ConfirmDialogConfig
import ai.exelyn.orbit.util.get
import ai.exelyn.orbit.util.set

fun Context.takeWebsiteBlockerListsChangedNotice(): ConfirmDialogConfig? {
    val prefs = PreferenceManager.getDefaultSharedPreferences(this)
    if (!prefs[WebsiteBlocker.LISTS_CHANGED_NOTICE]) return null
    prefs[WebsiteBlocker.LISTS_CHANGED_NOTICE] = false
    return ConfirmDialogConfig(
        title = getString(R.string.website_blocker_lists_changed_title),
        message = getString(R.string.website_blocker_lists_changed_message),
        positiveLabel = getString(R.string.action_ok)
    )
}
