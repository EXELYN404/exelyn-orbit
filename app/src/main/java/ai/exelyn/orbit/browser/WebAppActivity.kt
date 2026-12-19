package ai.exelyn.orbit.browser

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.core.graphics.ColorUtils
import androidx.preference.PreferenceManager
import ai.exelyn.orbit.customtheme.resolveThemeChrome
import ai.exelyn.orbit.shortcuts.ShortcutIconRenderer
import ai.exelyn.orbit.shortcuts.ShortcutStore
import ai.exelyn.orbit.shortcuts.WebAppShortcut
import ai.exelyn.orbit.ui.theme.AppearancePrefs
import ai.exelyn.orbit.util.get

class WebAppActivity : MainActivity() {

    private var shortcutId: String? = null

    override val webAppShortcutId: String? get() = shortcutId

    override val isWebApp: Boolean get() = true

    override fun onCreate(savedInstanceState: Bundle?) {
        shortcutId = shortcutIdOf(intent)
        super.onCreate(savedInstanceState)
    }

    override fun onResume() {
        super.onResume()
        if (isFinishing) return
        val shortcut = shortcutId?.let { ShortcutStore.get(this, it) }
        if (shortcut?.opensAsApp != true) {
            finishAndRemoveTask()
            return
        }
        applyTaskDescription(shortcut)
    }

    override fun tabIntent(tabId: String): Intent = launchIntent(this, shortcutId.orEmpty())

    @Suppress("DEPRECATION")
    private fun applyTaskDescription(shortcut: WebAppShortcut) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        val chrome = resolveThemeChrome(this, prefs[AppearancePrefs.THEME].trim().lowercase(), prefs[AppearancePrefs.ACCENT], prefs[AppearancePrefs.INTENSITY])
        val color = ColorUtils.setAlphaComponent(shortcut.themeColor ?: chrome.statusBar, 255)
        setTaskDescription(ActivityManager.TaskDescription(shortcut.name, ShortcutIconRenderer.render(this, shortcut).bitmap, color))
    }

    companion object {
        private const val SCHEME = "orbit-webapp"

        fun launchIntent(context: Context, shortcutId: String): Intent =
            Intent(Intent.ACTION_VIEW, Uri.Builder().scheme(SCHEME).authority(shortcutId).build())
                .setClass(context, WebAppActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NEW_DOCUMENT)

        private fun shortcutIdOf(intent: Intent?): String? =
            intent?.data?.takeIf { it.scheme == SCHEME }?.authority
    }
}
