package ai.exelyn.orbit.browser.delegates

import ai.exelyn.orbit.browser.MainActivity
import ai.exelyn.orbit.privacy.PrivacyPrefs
import ai.exelyn.orbit.profiles.ProfileWiper
import ai.exelyn.orbit.util.OrbitExit

internal fun MainActivity.exitOrbit() {
    recordBrowsingMode()
    if (PrivacyPrefs.closesTabsOnExit(prefs)) discardSavedTabs() else saveTabs(blocking = true)
    ProfileWiper.purgeTemporary(this, synchronous = true)
    OrbitExit.run(this)
}
