package ai.exelyn.orbit.browser.webview

import android.annotation.SuppressLint
import android.content.Context
import android.util.SparseArray
import android.view.MotionEvent
import android.view.ViewStructure
import android.view.autofill.AutofillValue
import android.webkit.WebView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import ai.exelyn.orbit.browser.media.TabAudioState
import android.graphics.Rect
import android.view.ActionMode
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import ai.exelyn.orbit.R
import ai.exelyn.orbit.privacy.IncognitoKeyboard
import ai.exelyn.orbit.translation.PageTranslator
import org.json.JSONTokener
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.lifecycle.lifecycleScope
import ai.exelyn.orbit.browser.home.HomeTileIconFetcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class OrbitWebView(context: Context) : WebView(context) {

    @Volatile
    var autofillAllowed: Boolean = true

    var incognitoTab: Boolean = false

    var customUserAgent: String? = null

    internal var appliedDesktopMode: Boolean = false

    var findRequestHandler: ((String) -> Unit)? = null

    var returnedHomeOnBack = false
        private set
    private var clearHistoryOnFinish = false

    val pageState = PageState()

    private var manifestJob: Job? = null

    fun detectManifest(pageUrl: String) {
        manifestJob?.cancel()
        if (incognitoTab || !pageUrl.startsWith("http", ignoreCase = true)) return
        evaluateJavascript(MANIFEST_HREF_SCRIPT) { raw ->
            val href = runCatching { JSONTokener(raw.orEmpty()).nextValue() as? String }.getOrNull()
                ?.takeIf { it.startsWith("http", ignoreCase = true) } ?: return@evaluateJavascript
            val scope = findViewTreeLifecycleOwner()?.lifecycleScope ?: return@evaluateJavascript
            manifestJob = scope.launch {
                val manifest = HomeTileIconFetcher.loadManifest(href)
                if (url == pageUrl) pageState.onManifest(manifest)
            }
        }
    }

    fun syncHistoryState() {
        pageState.onCanGoBack(canGoBack())
        pageState.onCanGoForward(canGoForward())
    }

    override fun stopLoading() {
        super.stopLoading()
        pageState.onStopped()
    }

    fun loadUrlReplacingHistory(url: String) {
        returnedHomeOnBack = true
        clearHistoryOnFinish = true
        loadUrl(url)
    }

    fun onBackHistoryPageFinished() {
        if (!clearHistoryOnFinish) return
        clearHistoryOnFinish = false
        clearHistory()
    }

    fun onBackHistoryUpdated() {
        if (!clearHistoryOnFinish && canGoBack()) returnedHomeOnBack = false
    }

    override fun startActionMode(callback: ActionMode.Callback?, type: Int): ActionMode? {
        val wrapped = if (callback != null && findRequestHandler != null) FindMenuCallback(callback) else callback
        return super.startActionMode(wrapped, type)
    }

    private inner class FindMenuCallback(private val base: ActionMode.Callback) : ActionMode.Callback2() {
        override fun onCreateActionMode(mode: ActionMode, menu: Menu): Boolean =
            base.onCreateActionMode(mode, menu)

        override fun onPrepareActionMode(mode: ActionMode, menu: Menu): Boolean {
            val changed = base.onPrepareActionMode(mode, menu)
            if (menu.findItem(FIND_MENU_ID) != null) return changed
            menu.add(Menu.NONE, FIND_MENU_ID, FIND_MENU_ORDER, context.getString(R.string.menu_find_in_page))
                .setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER)
            return true
        }

        override fun onActionItemClicked(mode: ActionMode, item: MenuItem): Boolean {
            if (item.itemId != FIND_MENU_ID) return base.onActionItemClicked(mode, item)
            evaluateJavascript("window.getSelection().toString()") { raw ->
                val text = runCatching { JSONTokener(raw.orEmpty()).nextValue() as? String }.getOrNull()
                    ?.replace(Regex("\\s+"), " ")?.trim()?.take(FIND_SELECTION_MAX_CHARS).orEmpty()
                if (text.isNotEmpty()) findRequestHandler?.invoke(text)
            }
            mode.finish()
            return true
        }

        override fun onDestroyActionMode(mode: ActionMode) {
            base.onDestroyActionMode(mode)
        }

        override fun onGetContentRect(mode: ActionMode, view: View, outRect: Rect) {
            if (base is ActionMode.Callback2) base.onGetContentRect(mode, view, outRect) else super.onGetContentRect(mode, view, outRect)
        }
    }

    private companion object {
        const val FIND_MENU_ID = 0x4C46
        const val FIND_MENU_ORDER = 100
        const val FIND_SELECTION_MAX_CHARS = 200
        const val MANIFEST_HREF_SCRIPT = "(function(){var l=document.querySelector('link[rel~=\"manifest\" i]');return l?l.href:'';})()"
    }

    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection? {
        val connection = super.onCreateInputConnection(outAttrs)
        if (incognitoTab && IncognitoKeyboard.isEnabled(context)) {
            IncognitoKeyboard.apply(outAttrs)
        }
        return connection
    }

    var scrollListener: ((Int, Int) -> Unit)? = null
    var touchObserver: ((MotionEvent) -> Float)? = null

    private var touchDownTime = -1L
    private var touchStartedAtTop = false
    private var touchOverscrolledTop = false

    override fun onScrollChanged(l: Int, t: Int, oldl: Int, oldt: Int) {
        super.onScrollChanged(l, t, oldl, oldt)
        scrollListener?.invoke(t, oldt)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            touchDownTime = event.downTime
            touchStartedAtTop = !canScrollVertically(-1)
            touchOverscrolledTop = false
        }
        return super.onTouchEvent(event)
    }

    override fun onOverScrolled(scrollX: Int, scrollY: Int, clampedX: Boolean, clampedY: Boolean) {
        super.onOverScrolled(scrollX, scrollY, clampedX, clampedY)
        if (clampedY && scrollY <= 0 && touchStartedAtTop) touchOverscrolledTop = true
    }

    fun pullToRefreshVerdict(downTime: Long): Boolean? = when {
        downTime != touchDownTime -> null
        !touchStartedAtTop -> false
        touchOverscrolledTop -> true
        else -> null
    }

    var destroyListener: (() -> Unit)? = null

    val translator = PageTranslator(this)

    val audioState = TabAudioState()

    private val nativeMuteSupported: Boolean by lazy { WebViewFeature.isFeatureSupported(WebViewFeature.MUTE_AUDIO) }

    fun setAudioMuted(muted: Boolean) {
        audioState.muted = muted
        if (nativeMuteSupported) {
            WebViewCompat.setAudioMuted(this, muted)
        } else {
            evaluateJavascript(TabMediaControl.muteScript(muted), null)
        }
    }

    fun reapplyAudioMute() {
        if (audioState.muted && !nativeMuteSupported) evaluateJavascript(TabMediaControl.muteScript(true), null)
    }

    var keepVisibleInBackground: () -> Boolean = { false }

    var parked: Boolean = false

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (parked) return false
        val shift = touchObserver?.invoke(event) ?: 0f
        if (shift == 0f) return super.dispatchTouchEvent(event)
        event.offsetLocation(0f, shift)
        val handled = super.dispatchTouchEvent(event)
        event.offsetLocation(0f, -shift)
        return handled
    }

    private var actualWindowVisibility = VISIBLE
    private var appliedWindowVisibility = VISIBLE

    override fun onWindowVisibilityChanged(visibility: Int) {
        actualWindowVisibility = visibility
        appliedWindowVisibility = effectiveWindowVisibility()
        super.onWindowVisibilityChanged(appliedWindowVisibility)
    }

    fun refreshWindowVisibility() {
        val effective = effectiveWindowVisibility()
        if (effective == appliedWindowVisibility) return
        appliedWindowVisibility = effective
        super.onWindowVisibilityChanged(effective)
    }

    private fun effectiveWindowVisibility(): Int =
        if (actualWindowVisibility != VISIBLE && keepVisibleInBackground()) VISIBLE else actualWindowVisibility

    override fun destroy() {
        scrollListener = null
        touchObserver = null
        findRequestHandler = null
        translator.destroy()
        destroyListener?.let { listener ->
            destroyListener = null
            listener()
        }
        super.destroy()
    }

    private var pendingLoad: Pair<String, Map<String, String>?>? = null
    private var pendingLayoutListener: View.OnLayoutChangeListener? = null

    override fun loadUrl(url: String) {
        loadWhenReady(url, null)
    }

    override fun loadUrl(url: String, additionalHttpHeaders: Map<String, String>) {
        loadWhenReady(url, additionalHttpHeaders)
    }

    // Loading before the first layout gives the page a stale wide viewport. Defer attached
    // tabs until they have a real size; background tabs still load immediately.
    private fun loadWhenReady(url: String, headers: Map<String, String>?) {
        if (!isAttachedToWindow || (width > 0 && height > 0)) {
            pendingLoad = null
            clearPendingLayoutListener()
            loadNow(url, headers)
            return
        }
        pendingLoad = url to headers
        if (pendingLayoutListener != null) return
        val listener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            if (width > 0 && height > 0) {
                val pending = pendingLoad ?: return@OnLayoutChangeListener
                pendingLoad = null
                clearPendingLayoutListener()
                loadNow(pending.first, pending.second)
            }
        }
        pendingLayoutListener = listener
        addOnLayoutChangeListener(listener)
    }

    private fun clearPendingLayoutListener() {
        pendingLayoutListener?.let { removeOnLayoutChangeListener(it) }
        pendingLayoutListener = null
    }

    private fun loadNow(url: String, headers: Map<String, String>?) {
        if (headers != null) {
            super.loadUrl(upgradeForHttpsOnly(url), headers)
        } else {
            super.loadUrl(upgradeForHttpsOnly(url))
        }
    }

    private fun upgradeForHttpsOnly(url: String): String =
        (webViewClient as? OrbitWebViewClient)?.upgradeForHttpsOnly(url) ?: url

    override fun onProvideAutofillVirtualStructure(structure: ViewStructure?, flags: Int) {
        if (!autofillAllowed) return
        super.onProvideAutofillVirtualStructure(structure, flags)
    }

    override fun autofill(values: SparseArray<AutofillValue>) {
        if (!autofillAllowed) return
        super.autofill(values)
    }
}
