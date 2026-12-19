package ai.exelyn.orbit.browser.delegates

import ai.exelyn.orbit.browser.MainActivity
import ai.exelyn.orbit.browser.dialogs.HttpAuthRequest
import ai.exelyn.orbit.browser.dialogs.HttpsOnlyRequest
import ai.exelyn.orbit.browser.dialogs.SslWarningRequest

internal fun MainActivity.isCustomHttpAuthEnabled(): Boolean =
    prefs.getBoolean("custom_http_auth_enabled", true)

internal fun MainActivity.isCustomSslWarningEnabled(): Boolean =
    prefs.getBoolean("custom_ssl_warnings_enabled", true)

internal fun MainActivity.onHttpAuthRequest(request: HttpAuthRequest) {
    uiState.httpAuthRequest?.cancel()
    uiState.httpAuthRequest = request
}

internal fun MainActivity.onSslWarningRequest(request: SslWarningRequest) {
    uiState.sslWarningRequest?.cancel()
    uiState.sslWarningRequest = request
}

internal fun MainActivity.onHttpsOnlyBlockedRequest(request: HttpsOnlyRequest) {
    uiState.httpsOnlyRequest?.cancel()
    uiState.httpsOnlyRequest = request
}
