package ai.exelyn.orbit.browser

import ai.exelyn.orbit.shortcuts.ShortcutLinkScope
import ai.exelyn.orbit.shortcuts.ShortcutOverrides
import ai.exelyn.orbit.shortcuts.WebAppShortcut
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateMapOf
import ai.exelyn.orbit.blocker.blockedpage.WebsiteBlockedRequest
import ai.exelyn.orbit.bookmarks.FolderTreeEntry
import ai.exelyn.orbit.browser.dialogs.ColorPickerRequest
import ai.exelyn.orbit.browser.dialogs.CookiesControlExportRequest
import ai.exelyn.orbit.browser.dialogs.CookiesControlImportRequest
import ai.exelyn.orbit.browser.dialogs.CookiesControlRequest
import ai.exelyn.orbit.browser.dialogs.CreateShortcutRequest
import ai.exelyn.orbit.browser.dialogs.DateTimePickerRequest
import ai.exelyn.orbit.browser.dialogs.HttpAuthRequest
import ai.exelyn.orbit.browser.dialogs.HttpsOnlyRequest
import ai.exelyn.orbit.browser.dialogs.JsDialogRequest
import ai.exelyn.orbit.browser.dialogs.PopupAlertRequest
import ai.exelyn.orbit.browser.dialogs.RefreshLinkDialogRequest
import ai.exelyn.orbit.browser.dialogs.SelectPickerRequest
import ai.exelyn.orbit.browser.dialogs.SslWarningRequest
import ai.exelyn.orbit.browser.find.FindUiState
import ai.exelyn.orbit.browser.home.HomeEditRequest
import ai.exelyn.orbit.browser.sheets.ContentPreviewRequest
import ai.exelyn.orbit.browser.sheets.ImageLongPressRequest
import ai.exelyn.orbit.browser.sheets.LinkLongPressRequest
import ai.exelyn.orbit.browser.siteinfo.SiteInfoRequest
import ai.exelyn.orbit.browser.toolbar.ToolbarLayout
import ai.exelyn.orbit.browser.video.VideoUiState
import ai.exelyn.orbit.browser.webview.OpenInAppRequest
import ai.exelyn.orbit.browser.webview.PageState
import ai.exelyn.orbit.browser.desktop.DesktopMode
import ai.exelyn.orbit.downloads.DownloadConflictDialogRequest
import ai.exelyn.orbit.downloads.mega.MegaLink
import ai.exelyn.orbit.parental.ParentalGateRequest
import ai.exelyn.orbit.quiver.QuiverGuardBlockedRequest
import ai.exelyn.orbit.tabs.TabBarPlacement
import ai.exelyn.orbit.tabs.TabGroupBarState
import ai.exelyn.orbit.tabs.TabStripState
import ai.exelyn.orbit.translation.TranslateBarRequest
import ai.exelyn.orbit.ui.WebPermissionDialogRequest
import ai.exelyn.orbit.ui.listscreen.ConfirmDialogConfig
import ai.exelyn.orbit.userscripts.UserScriptInstallPromptRequest

internal data class MegaOffer(val link: MegaLink, val userAgent: String)

internal enum class AddressBarPosition { TOP, BOTTOM, SPLIT }

internal enum class SuggestionType { FIND_IN_PAGE, TAB, BOOKMARK, HISTORY, SUGGESTION }

internal data class SuggestionItem(
    val query: String,
    val displayText: String,
    val type: SuggestionType,
    val tabId: String? = null
)

internal class MainUiState(private val desktopMode: DesktopMode) {

    var addressBarPosition by mutableStateOf(AddressBarPosition.BOTTOM)

    var addressBarTextTop by mutableStateOf("")
    var addressBarTextBottom by mutableStateOf("")
    var addressBarSecureTop by mutableStateOf(true)
    var addressBarSecureBottom by mutableStateOf(true)

    var searchOverlayOpen by mutableStateOf(false)
    var searchOverlayIsBottom by mutableStateOf(false)
    var searchQuery by mutableStateOf("")
    var suggestions by mutableStateOf<List<SuggestionItem>>(emptyList())


    var activePage by mutableStateOf(PageState.NONE)
    val pageLoadProgress: Int get() = activePage.progress
    val isPageLoading: Boolean get() = activePage.isLoading

    val canGoBack: Boolean get() = activePage.canGoBack
    val canGoForward: Boolean get() = activePage.canGoForward
    var isBookmarked by mutableStateOf(false)
    var hasActiveUrl by mutableStateOf(false)
    var isHomePage by mutableStateOf(false)
    val isDesktopMode: Boolean get() = !isHomePage && desktopMode.enabled
    var homepageRefresh by mutableIntStateOf(0)

    var bookmarkFolderDialogOpen by mutableStateOf(false)
    var bookmarkFolderTree by mutableStateOf<List<FolderTreeEntry>>(emptyList())
    var pendingBookmarkUrl by mutableStateOf("")
    var pendingBookmarkTitle by mutableStateOf("")

    var tabCountText by mutableStateOf("1")
    var isIncognito by mutableStateOf(false)
    var isMediaCaptureEnabled by mutableStateOf(true)
    var showHomeButton by mutableStateOf(true)
    var homeButtonOnRight by mutableStateOf(false)
    var stripUrlScheme by mutableStateOf(true)
    var toolbarLayout by mutableStateOf(ToolbarLayout.DEFAULT)
    var activeTabId by mutableStateOf<String?>(null)
    val megaOffers = mutableStateMapOf<String, MegaOffer>()

    var topBarFraction by mutableFloatStateOf(0f)
    var bottomBarFraction by mutableFloatStateOf(0f)

    var topBarAnimating: Boolean = false
    var bottomBarAnimating: Boolean = false
    var barsTargetHidden: Boolean = false

    var topBarFullHeightPx by mutableIntStateOf(0)
    var bottomBarFullHeightPx by mutableIntStateOf(0)
    var statusBarInsetPx by mutableIntStateOf(0)
    var cachedStatusBarInsetPx by mutableIntStateOf(0)
    var navBarInsetPx by mutableIntStateOf(0)
    var systemNavInsetPx by mutableIntStateOf(0)
    var hideStatusBar by mutableStateOf(false)
    var hideSystemNavigation by mutableStateOf(false)

    var contentPaddingTopPx by mutableIntStateOf(0)
    var contentPaddingBottomPx by mutableIntStateOf(0)
    var chromeTopInsetPx by mutableIntStateOf(0)
    var translateBarInsetPx by mutableIntStateOf(0)
    var imeInsetPx by mutableIntStateOf(0)

    var isFullscreen by mutableStateOf(false)
    val video = VideoUiState()
    val find = FindUiState()
    var isShortcutFrameless by mutableStateOf(false)
    var framelessThemeColor by mutableStateOf<Int?>(null)
    var framelessLinkScope: ShortcutLinkScope? = null
    var activeShortcut: WebAppShortcut? = null
    val shortcutOverrides: ShortcutOverrides? get() = activeShortcut?.overrides

    var imageLongPressRequest by mutableStateOf<ImageLongPressRequest?>(null)
    var linkLongPressRequest by mutableStateOf<LinkLongPressRequest?>(null)
    var contentPreviewRequest by mutableStateOf<ContentPreviewRequest?>(null)
    var selectPickerRequest by mutableStateOf<SelectPickerRequest?>(null)
    var jsDialogRequest by mutableStateOf<JsDialogRequest?>(null)
    var dateTimePickerRequest by mutableStateOf<DateTimePickerRequest?>(null)
    var colorPickerRequest by mutableStateOf<ColorPickerRequest?>(null)
    var httpAuthRequest by mutableStateOf<HttpAuthRequest?>(null)
    var sslWarningRequest by mutableStateOf<SslWarningRequest?>(null)
    var httpsOnlyRequest by mutableStateOf<HttpsOnlyRequest?>(null)

    var confirmDialogConfig by mutableStateOf<ConfirmDialogConfig?>(null)
    var conflictDialogRequest by mutableStateOf<DownloadConflictDialogRequest?>(null)
    var webPermissionDialogRequest by mutableStateOf<WebPermissionDialogRequest?>(null)
    var popupAlertRequest by mutableStateOf<PopupAlertRequest?>(null)
    var refreshLinkDialogRequest by mutableStateOf<RefreshLinkDialogRequest?>(null)
    var profilePickerOpen by mutableStateOf(false)
    var profileRevision by mutableIntStateOf(0)
    var tabGroupBar by mutableStateOf<TabGroupBarState?>(null)
    var tabMenuFocusGroupId by mutableStateOf<String?>(null)
    var tabsRevision by mutableIntStateOf(0)
    var tabStrip by mutableStateOf<TabStripState?>(null)
    var tabStripNewGroupTabId by mutableStateOf<String?>(null)
    var tabStripPosition by mutableStateOf(TabBarPlacement.FOLLOW)
    var tabGroupBarPosition by mutableStateOf(TabBarPlacement.FOLLOW)
    var cookiesControlRequest by mutableStateOf<CookiesControlRequest?>(null)
    var siteInfoRequest by mutableStateOf<SiteInfoRequest?>(null)
    var cookiesControlExportRequest by mutableStateOf<CookiesControlExportRequest?>(null)
    var cookiesControlImportRequest by mutableStateOf<CookiesControlImportRequest?>(null)
    var createShortcutRequest by mutableStateOf<CreateShortcutRequest?>(null)
    var favoriteRequest by mutableStateOf<HomeEditRequest?>(null)
    var openInAppRequest by mutableStateOf<OpenInAppRequest?>(null)
    var userScriptInstallPromptRequest by mutableStateOf<UserScriptInstallPromptRequest?>(null)
    var websiteBlockedRequest by mutableStateOf<WebsiteBlockedRequest?>(null)
    var parentalGate by mutableStateOf<ParentalGateRequest?>(null)
    var quiverGuardBlockedRequest by mutableStateOf<QuiverGuardBlockedRequest?>(null)
    var translateBarRequest by mutableStateOf<TranslateBarRequest?>(null)
    var showTranslateButton by mutableStateOf(true)
}
