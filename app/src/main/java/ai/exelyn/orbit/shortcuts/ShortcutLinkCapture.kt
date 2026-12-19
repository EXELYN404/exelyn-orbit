package ai.exelyn.orbit.shortcuts

import android.content.Context
import android.content.Intent
import android.net.Uri
import ai.exelyn.orbit.browser.MainActivity

object ShortcutLinkCapture {

    fun intentFor(context: Context, url: String): Intent? {
        if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) return null
        val shortcut = runCatching { ShortcutStore.getAll(context) }.getOrDefault(emptyList())
            .firstOrNull { it.overrides.captureLinks && ShortcutLinkScope.forShortcut(it)?.contains(url) == true }
            ?: return null
        return ShortcutPinner.launchIntent(context, shortcut)
            .setData(Uri.parse(url))
            .putExtra(MainActivity.EXTRA_SHORTCUT_TARGET_URL, url)
    }
}
