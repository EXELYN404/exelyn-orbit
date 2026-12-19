package ai.exelyn.orbit.browser

import ai.exelyn.orbit.browser.delegates.applyBackgroundPlaybackSetting
import ai.exelyn.orbit.browser.delegates.refreshDataSaverSiteState
import ai.exelyn.orbit.browser.media.BackgroundPlayback
import ai.exelyn.orbit.quiver.engine.QuiverGuardWebIntegration
import ai.exelyn.orbit.settings.datasaver.DataSaverSiteException
import ai.exelyn.orbit.shortcuts.ShortcutOverrides
import java.lang.ref.WeakReference

internal object ShortcutRuntime {

    private var owner: WeakReference<MainActivity>? = null
    private var applied: ShortcutOverrides? = null
    private var appliedSite: String? = null

    fun activate(activity: MainActivity, overrides: ShortcutOverrides?, site: String?) {
        owner = WeakReference(activity)
        if (overrides == applied && site == appliedSite) return
        val previous = applied
        applied = overrides
        appliedSite = site
        if (previous?.backgroundPlayback != overrides?.backgroundPlayback) {
            BackgroundPlayback.override = overrides?.backgroundPlayback
            activity.applyBackgroundPlaybackSetting()
        }
        val dataSaverSite = site?.takeIf { overrides?.dataSaverOff == true }
        if (dataSaverSite != DataSaverSiteException.overrideSite) {
            DataSaverSiteException.setOverrideSite(dataSaverSite)
            activity.refreshDataSaverSiteState()
        }
        QuiverGuardWebIntegration.overrideSite = site?.takeIf { overrides?.quiverGuardOff == true }
    }

    fun release(activity: MainActivity) {
        if (owner?.get() !== activity) return
        activate(activity, null, null)
        owner = null
    }
}
