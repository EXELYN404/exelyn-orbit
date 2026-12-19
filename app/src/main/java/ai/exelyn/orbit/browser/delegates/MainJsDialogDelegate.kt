package ai.exelyn.orbit.browser.delegates

import ai.exelyn.orbit.browser.MainActivity
import ai.exelyn.orbit.browser.dialogs.JsDialogRequest

internal fun MainActivity.isCustomJsDialogsEnabled(): Boolean =
    prefs.getBoolean("custom_js_dialogs_enabled", true)

internal fun MainActivity.onJsDialogRequest(request: JsDialogRequest) {
    uiState.jsDialogRequest?.cancel()
    uiState.jsDialogRequest = request
}
