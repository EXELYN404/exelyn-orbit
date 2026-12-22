package ai.exelyn.orbit.browser.lyn

internal data class ContentInsets(val topPx: Int, val bottomPx: Int)

/**
 * Binding for the Lyn browser core (`lyn/src/orbit_core.lyn`).
 *
 * The Lyn module owns URL normalization, user-agent policy, viewport inset
 * arithmetic, tab focus selection and retry policy. Every entry point returns
 * `null` when the native library is unavailable so callers can fall back
 * without changing behaviour.
 */
internal object LynCore {

    private const val LIBRARY = "orbit_core"
    private const val EXPECTED_ABI = 1

    val available: Boolean = runCatching {
        System.loadLibrary(LIBRARY)
        nativeAbiVersion() == EXPECTED_ABI
    }.getOrDefault(false)

    fun normalizeUrl(input: String, searchUrl: String): String? {
        if (!available || input.isEmpty() || searchUrl.isEmpty()) return null
        return runCatching { nativeNormalizeUrl(input, searchUrl) }
            .getOrNull()
            ?.takeIf { it.isNotEmpty() }
    }

    fun resolveUserAgent(defaultUserAgent: String, desktop: Boolean): String? {
        if (!available || defaultUserAgent.isEmpty()) return null
        return runCatching { nativeResolveUserAgent(defaultUserAgent, desktop) }
            .getOrNull()
            ?.takeIf { it.isNotEmpty() }
    }

    fun computeContentInsets(
        statusBarPx: Int,
        topBarPx: Int,
        topCollapsed: Boolean,
        bannerPx: Int,
        bottomBarPx: Int,
        bottomCollapsed: Boolean,
        systemNavPx: Int,
        imePx: Int,
        findTopPx: Int,
        findBottomPx: Int,
        fullscreen: Boolean
    ): ContentInsets? {
        if (!available) return null
        val packed = runCatching {
            nativeComputeContentInsets(
                statusBarPx.coerceAtLeast(0),
                topBarPx.coerceAtLeast(0),
                topCollapsed,
                bannerPx.coerceAtLeast(0),
                bottomBarPx.coerceAtLeast(0),
                bottomCollapsed,
                systemNavPx.coerceAtLeast(0),
                imePx.coerceAtLeast(0),
                findTopPx.coerceAtLeast(0),
                findBottomPx.coerceAtLeast(0),
                fullscreen
            )
        }.getOrNull() ?: return null
        return ContentInsets((packed ushr 32).toInt(), (packed and 0xFFFF_FFFFL).toInt())
    }

    fun nextActiveIndex(closedIndex: Int, tabCount: Int, activeIndex: Int): Int? {
        if (!available || tabCount <= 0) return null
        if (closedIndex !in 0 until tabCount || activeIndex !in 0 until tabCount) return null
        return runCatching { nativeNextActiveIndex(closedIndex, tabCount, activeIndex) }.getOrNull()
    }

    fun shouldRetryMainFrame(errorCode: Int, attempts: Int): Boolean {
        if (!available || attempts < 0) return false
        return runCatching { nativeShouldRetry(errorCode, attempts) }.getOrDefault(false)
    }

    fun shouldUpgradeHttps(url: String, httpsOnly: Boolean, hostAllowed: Boolean): Boolean? {
        if (!available || url.isEmpty()) return null
        return runCatching { nativeShouldUpgradeHttps(url, httpsOnly, hostAllowed) }.getOrNull()
    }

    fun isSecureUrl(url: String): Boolean? {
        if (!available || url.isEmpty()) return null
        return runCatching { nativeIsSecureUrl(url) }.getOrNull()
    }

    private external fun nativeAbiVersion(): Int
    private external fun nativeNormalizeUrl(input: String, searchUrl: String): String?
    private external fun nativeResolveUserAgent(defaultUserAgent: String, desktop: Boolean): String?
    private external fun nativeComputeContentInsets(
        statusBarPx: Int,
        topBarPx: Int,
        topCollapsed: Boolean,
        bannerPx: Int,
        bottomBarPx: Int,
        bottomCollapsed: Boolean,
        systemNavPx: Int,
        imePx: Int,
        findTopPx: Int,
        findBottomPx: Int,
        fullscreen: Boolean
    ): Long
    private external fun nativeNextActiveIndex(closedIndex: Int, tabCount: Int, activeIndex: Int): Int
    private external fun nativeShouldRetry(errorCode: Int, attempts: Int): Boolean
    private external fun nativeShouldUpgradeHttps(url: String, httpsOnly: Boolean, hostAllowed: Boolean): Boolean
    private external fun nativeIsSecureUrl(url: String): Boolean
}
