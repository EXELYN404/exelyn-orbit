package ai.exelyn.orbit.browser.delegates

import android.content.Intent
import android.net.Uri
import android.net.http.SslCertificate
import androidx.lifecycle.lifecycleScope
import ai.exelyn.orbit.BuildConfig
import ai.exelyn.orbit.R
import ai.exelyn.orbit.browser.MainActivity
import ai.exelyn.orbit.browser.home.isOrbitHomeUrl
import ai.exelyn.orbit.browser.siteinfo.SiteInfoCertificate
import ai.exelyn.orbit.browser.siteinfo.SiteInfoPermission
import ai.exelyn.orbit.browser.siteinfo.SiteInfoRequest
import ai.exelyn.orbit.browser.webview.OrbitWebViewClient
import ai.exelyn.orbit.settings.SettingsActivity
import ai.exelyn.orbit.settings.sitepermissions.SitePermissionDatabase
import ai.exelyn.orbit.settings.sitepermissions.SitePermissionManager
import ai.exelyn.orbit.ui.showOrbitSnackbar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONTokener

private val SiteInfoPermissionTypes = listOf(
    SitePermissionDatabase.TYPE_CAMERA,
    SitePermissionDatabase.TYPE_MIC,
    SitePermissionDatabase.TYPE_LOCATION,
    SitePermissionDatabase.TYPE_NOTIFICATION,
    SitePermissionDatabase.TYPE_CLIPBOARD
)

internal fun MainActivity.openSiteInfo(): Boolean {
    val tab = tabManager.activeTab ?: return false
    val webView = tab.webView
    val url = webView.url?.takeUnless { isOrbitHomeUrl(it) } ?: return false
    val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
    val scheme = uri.scheme?.lowercase()
    if (scheme != "http" && scheme != "https") return false
    val host = uri.host ?: return false
    val certificate = if (scheme == "https") webView.certificate?.let(::siteInfoCertificate) else null
    val isSecure = scheme == "https"
    val isCertificateException = isSecure && (webView.webViewClient as? OrbitWebViewClient)?.hasSslException(host) == true
    val canManageCookies = !tab.isIncognito

    val settings = webView.settings
    val nativeInfo = buildString {
        appendLine("App: ${BuildConfig.VERSION_NAME}")
        appendLine("Desktop enabled: ${desktopMode.enabled}")
        appendLine("Desktop applied: ${webView.appliedDesktopMode}")
        appendLine("Wide viewport: ${settings.useWideViewPort}")
        appendLine("Overview mode: ${settings.loadWithOverviewMode}")
        appendLine("Custom UA: ${webView.customUserAgent ?: "(none)"}")
        appendLine("UA: ${settings.userAgentString}")
    }

    uiState.siteInfoRequest = SiteInfoRequest(
        url = url,
        isIncognito = tab.isIncognito,
        host = host,
        isSecure = isSecure && !isCertificateException,
        isCertificateException = isCertificateException,
        certificate = certificate,
        permissions = emptyList(),
        canManageCookies = canManageCookies,
        pageInfo = nativeInfo
    )
    lifecycleScope.launch {
        val permissions = withContext(Dispatchers.IO) { loadSiteInfoPermissions(host) }
        uiState.siteInfoRequest?.takeIf { it.url == url }?.let {
            it.copy(permissions = permissions)
        }
    }
    webView.evaluateJavascript(PAGE_INFO_SCRIPT) { raw ->
        val js = runCatching { JSONTokener(raw.orEmpty()).nextValue() as? String }.getOrNull() ?: raw.orEmpty()
        uiState.siteInfoRequest?.takeIf { it.url == url }?.let {
            it.copy(pageInfo = nativeInfo + "\n" + js)
        }
    }
    return true
}

private const val PAGE_INFO_SCRIPT = """
(function() {
    var m = document.querySelector('meta[name="viewport"]');
    return [
        'innerWidth: ' + window.innerWidth,
        'clientWidth: ' + document.documentElement.clientWidth,
        'screenWidth: ' + screen.width,
        'viewport: ' + (m ? m.getAttribute('content') : '(none)'),
        'touchPoints: ' + navigator.maxTouchPoints,
        'platform: ' + navigator.platform,
        'desktopScript: ' + (window.__orbitDesktopMode === true)
    ].join('\n');
})()
""".trimIndent()

internal fun MainActivity.changeSiteInfoPermission(host: String, type: String, state: String?) {
    lifecycleScope.launch {
        val permissions = withContext(Dispatchers.IO) {
            if (state == null) {
                SitePermissionManager.deleteEntry(this@changeSiteInfoPermission, host, type)
            } else {
                SitePermissionManager.setState(this@changeSiteInfoPermission, host, type, state)
            }
            loadSiteInfoPermissions(host)
        }
        uiState.siteInfoRequest?.takeIf { it.host == host }?.let { uiState.siteInfoRequest = it.copy(permissions = permissions) }
    }
}

internal fun MainActivity.resetSiteInfoPermissions(host: String) {
    lifecycleScope.launch {
        withContext(Dispatchers.IO) {
            SiteInfoPermissionTypes.forEach { SitePermissionManager.deleteEntry(this@resetSiteInfoPermissions, host, it) }
        }
        uiState.siteInfoRequest?.takeIf { it.host == host }?.let { uiState.siteInfoRequest = it.copy(permissions = emptyList()) }
        showOrbitSnackbar(getString(R.string.site_info_permissions_reset, host.removePrefix("www.")))
    }
}

internal fun MainActivity.openSiteInfoCookies() {
    uiState.siteInfoRequest = null
    openCookiesControl()
}

internal fun MainActivity.openSiteInfoSiteSettings() {
    uiState.siteInfoRequest = null
    startActivity(
        Intent(this, SettingsActivity::class.java)
            .putExtra(SettingsActivity.EXTRA_OPEN_FRAGMENT, "site_settings")
    )
}

private fun MainActivity.loadSiteInfoPermissions(host: String): List<SiteInfoPermission> =
    SiteInfoPermissionTypes.mapNotNull { type ->
        when (val state = SitePermissionManager.getState(this, host, type)) {
            SitePermissionDatabase.STATE_ALLOW, SitePermissionDatabase.STATE_DENY -> SiteInfoPermission(type, state)
            else -> null
        }
    }

private fun siteInfoCertificate(certificate: SslCertificate): SiteInfoCertificate =
    SiteInfoCertificate(
        issuedTo = certificate.issuedTo?.let { it.cName?.takeIf(String::isNotBlank) ?: it.oName?.takeIf(String::isNotBlank) },
        issuedBy = certificate.issuedBy?.let { it.oName?.takeIf(String::isNotBlank) ?: it.cName?.takeIf(String::isNotBlank) },
        validFrom = runCatching { certificate.validNotBeforeDate?.time ?: 0L }.getOrDefault(0L),
        validUntil = runCatching { certificate.validNotAfterDate?.time ?: 0L }.getOrDefault(0L)
    )
