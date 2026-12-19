package ai.exelyn.orbit.app

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Bundle
import androidx.appcompat.app.AppCompatDelegate
import androidx.preference.PreferenceManager
import ai.exelyn.orbit.crash.CrashHandler
import ai.exelyn.orbit.settings.datasaver.DataSaverMode
import ai.exelyn.orbit.util.LocaleHelper
import ai.exelyn.orbit.ui.theme.SystemDarkState
import ai.exelyn.orbit.util.loadMeasurementSystemPreference
import java.lang.ref.WeakReference
import ai.exelyn.orbit.ui.theme.AppearancePrefs
import ai.exelyn.orbit.util.get
import ai.exelyn.orbit.browser.network.NetworkSwitchMonitor
import ai.exelyn.orbit.downloads.OrbitDownloadManager
import ai.exelyn.orbit.privacy.PrivacyGuard
import ai.exelyn.orbit.widget.DownloadsWidgetUpdater
import ai.exelyn.orbit.widget.SearchWidgetUpdater
import ai.exelyn.orbit.quiver.QuiverGuardAutoUpdater

class OrbitApplication : Application() {

    private var _currentActivity: WeakReference<Activity>? = null
    val currentActivity: Activity? get() = _currentActivity?.get()

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(LocaleHelper.wrapContext(base))
    }

    override fun onCreate() {
        super.onCreate()
        CrashHandler.install(this)
        applyNightMode()
        SystemDarkState.install(this)
        loadMeasurementSystemPreference(this)
        DataSaverMode.register(this)
        NetworkSwitchMonitor.register(this)
        PrivacyGuard.install(this)
        SearchWidgetUpdater.install(this)
        DownloadsWidgetUpdater.install(this)
        OrbitDownloadManager.init(this)
        QuiverGuardAutoUpdater.schedule(this)
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityStarted(activity: Activity) {}
            override fun onActivityResumed(activity: Activity) {
                _currentActivity = WeakReference(activity)
            }
            override fun onActivityPaused(activity: Activity) {
                if (_currentActivity?.get() === activity) _currentActivity = null
            }
            override fun onActivityStopped(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {
                if (_currentActivity?.get() === activity) _currentActivity = null
            }
        })
    }

    fun applyNightMode() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        val theme = prefs[AppearancePrefs.THEME].trim().lowercase()
        AppCompatDelegate.setDefaultNightMode(
            when (theme) {
                "dark" -> AppCompatDelegate.MODE_NIGHT_YES
                "light" -> AppCompatDelegate.MODE_NIGHT_NO
                else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            }
        )
    }
}
