package ai.exelyn.orbit.settings.browser
import ai.exelyn.orbit.browser.BuiltInSearchEngine
import ai.exelyn.orbit.settings.common.SettingsGroup
import ai.exelyn.orbit.tabs.InactiveTabsPolicy

import ai.exelyn.orbit.ui.OrbitSwitch
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import ai.exelyn.orbit.R
import ai.exelyn.orbit.settings.common.SettingsRow
import ai.exelyn.orbit.settings.common.SettingsScreenScaffold
import androidx.compose.ui.platform.LocalContext
import androidx.preference.PreferenceManager
import ai.exelyn.orbit.browser.SameAsNormalMode
import ai.exelyn.orbit.browser.customSearchEngineFor

@Composable
fun BrowserSettingsScreen(
    state: BrowserSettingsUiState,
    onHomepageRowClicked: () -> Unit,
    onSuggestionsRowClicked: () -> Unit,
    onDeleteInactiveTabsConfirmed: (String) -> Unit,
    onSearchEngineConfirmed: (String) -> Unit,
    onSearchSuggestionsApiConfirmed: (String) -> Unit,
    onIncognitoSearchEngineConfirmed: (String) -> Unit,
    onIncognitoSearchSuggestionsApiConfirmed: (String) -> Unit,
    onJavascriptRowClicked: () -> Unit,
    onBackgroundPlaybackRowClicked: () -> Unit,
    onVideoPlayerRowClicked: () -> Unit,
    onShortcutManagerRowClicked: () -> Unit,
    onWebsiteBlockerRowClicked: () -> Unit,
    onQuiverGuardRowClicked: () -> Unit,
    onIncognitoSearchHistoryRowClicked: () -> Unit,
    onUserScriptsRowClicked: () -> Unit,
    onRememberBrowsingModeRowClicked: () -> Unit,
    onProfilesRowClicked: () -> Unit,
    onCustomSelectMenusRowClicked: () -> Unit,
    onCustomJsDialogsRowClicked: () -> Unit,
    onCustomHttpAuthRowClicked: () -> Unit,
    onCustomSslWarningsRowClicked: () -> Unit,
    onCustomDateTimePickersRowClicked: () -> Unit,
    onCustomColorPickerRowClicked: () -> Unit,
    onTranslationsRowClicked: () -> Unit,
    onFindInPageRowClicked: () -> Unit,
    onBookmarksRowClicked: () -> Unit
) {
    SettingsScreenScaffold(
        overlay = {
            if (state.deleteInactiveTabsDialogOpen) {
                InactiveTabsDialog(
                    current = state.deleteInactiveTabs,
                    onConfirm = onDeleteInactiveTabsConfirmed,
                    onDismiss = { state.deleteInactiveTabsDialogOpen = false }
                )
            }
            if (state.searchEngineDialogOpen) {
                SearchEngineDialog(
                    current = state.searchEngine,
                    onConfirm = onSearchEngineConfirmed,
                    onDismiss = { state.searchEngineDialogOpen = false }
                )
            }
            if (state.searchSuggestionsApiDialogOpen) {
                SearchSuggestionsApiDialog(
                    current = state.searchSuggestionsApi,
                    onConfirm = onSearchSuggestionsApiConfirmed,
                    onDismiss = { state.searchSuggestionsApiDialogOpen = false }
                )
            }
            if (state.incognitoSearchEngineDialogOpen) {
                SearchEngineDialog(
                    current = state.incognitoSearchEngine,
                    onConfirm = onIncognitoSearchEngineConfirmed,
                    onDismiss = { state.incognitoSearchEngineDialogOpen = false },
                    titleRes = R.string.incognito_search_engine_title,
                    showSameAsNormal = true
                )
            }
            if (state.incognitoSearchSuggestionsApiDialogOpen) {
                SearchSuggestionsApiDialog(
                    current = state.incognitoSearchSuggestionsApi,
                    onConfirm = onIncognitoSearchSuggestionsApiConfirmed,
                    onDismiss = { state.incognitoSearchSuggestionsApiDialogOpen = false },
                    titleRes = R.string.incognito_search_suggestions_api_title,
                    showSameAsNormal = true
                )
            }
        }
    ) {
        SettingsGroup(BrowserSettings.SEARCH) {
            SettingsRow(
                BrowserSettings.SEARCH_ENGINE,
                onClick = { state.searchEngineDialogOpen = true },
                summary = engineSummaryText(state.searchEngine)
            )
            SettingsRow(
                BrowserSettings.SEARCH_SUGGESTIONS_API,
                onClick = { state.searchSuggestionsApiDialogOpen = true },
                summary = if (state.searchSuggestionsApi == "off") stringResource(R.string.suggestions_api_off) else engineSummaryText(state.searchSuggestionsApi)
            )
            SettingsRow(BrowserSettings.SUGGESTIONS, onClick = onSuggestionsRowClicked)
        }

        SettingsGroup(BrowserSettings.HOMEPAGE_SECTION) {
            SettingsRow(BrowserSettings.HOMEPAGE, onClick = onHomepageRowClicked)
        }


        SettingsGroup(BrowserSettings.TABS) {
            SettingsRow(
                BrowserSettings.DELETE_INACTIVE_TABS,
                onClick = { state.deleteInactiveTabsDialogOpen = true },
                summary = deleteInactiveTabsSummaryText(state.deleteInactiveTabs)
            )
        }

        SettingsGroup(BrowserSettings.WEB_CONTENT) {
            SettingsRow(
                BrowserSettings.JAVASCRIPT,
                onClick = onJavascriptRowClicked,
                trailing = { OrbitSwitch(checked = state.javascriptEnabled) }
            )
            SettingsRow(
                BrowserSettings.BACKGROUND_PLAYBACK,
                onClick = onBackgroundPlaybackRowClicked,
                trailing = { OrbitSwitch(checked = state.backgroundPlayback) }
            )
            SettingsRow(BrowserSettings.VIDEO_PLAYER, onClick = onVideoPlayerRowClicked)
            SettingsRow(BrowserSettings.TRANSLATIONS, onClick = onTranslationsRowClicked)
            SettingsRow(BrowserSettings.FIND_IN_PAGE, onClick = onFindInPageRowClicked)
            SettingsRow(BrowserSettings.USER_SCRIPTS, onClick = onUserScriptsRowClicked)
        }

        SettingsGroup(BrowserSettings.TOOLS) {
            SettingsRow(BrowserSettings.BOOKMARKS, onClick = onBookmarksRowClicked)
            SettingsRow(BrowserSettings.PROFILES, onClick = onProfilesRowClicked)
            SettingsRow(BrowserSettings.SHORTCUT_MANAGER, onClick = onShortcutManagerRowClicked)
        }

        SettingsGroup(BrowserSettings.PROTECTION) {
            SettingsRow(BrowserSettings.WEBSITE_BLOCKER, onClick = onWebsiteBlockerRowClicked)
            SettingsRow(BrowserSettings.QUIVER_GUARD, onClick = onQuiverGuardRowClicked)
        }

        SettingsGroup(BrowserSettings.INCOGNITO) {
            SettingsRow(
                BrowserSettings.INCOGNITO_SEARCH_ENGINE,
                onClick = { state.incognitoSearchEngineDialogOpen = true },
                summary = if (state.incognitoSearchEngine == SameAsNormalMode) {
                    stringResource(R.string.search_same_as_normal_summary, engineSummaryText(state.searchEngine))
                } else {
                    engineSummaryText(state.incognitoSearchEngine)
                }
            )
            SettingsRow(
                BrowserSettings.INCOGNITO_SEARCH_SUGGESTIONS_API,
                onClick = { state.incognitoSearchSuggestionsApiDialogOpen = true },
                summary = when (state.incognitoSearchSuggestionsApi) {
                    SameAsNormalMode -> stringResource(
                        R.string.search_same_as_normal_summary,
                        if (state.searchSuggestionsApi == "off") stringResource(R.string.suggestions_api_off) else engineSummaryText(state.searchSuggestionsApi)
                    )
                    "off" -> stringResource(R.string.suggestions_api_off)
                    else -> engineSummaryText(state.incognitoSearchSuggestionsApi)
                }
            )
            SettingsRow(
                BrowserSettings.INCOGNITO_SEARCH_HISTORY,
                onClick = onIncognitoSearchHistoryRowClicked,
                trailing = { OrbitSwitch(checked = state.incognitoSearchHistory) }
            )
            SettingsRow(
                BrowserSettings.REMEMBER_BROWSING_MODE,
                onClick = onRememberBrowsingModeRowClicked,
                trailing = { OrbitSwitch(checked = state.rememberBrowsingMode) }
            )
        }

        SettingsGroup(BrowserSettings.CUSTOM_PROMPTS) {
            SettingsRow(
                BrowserSettings.CUSTOM_SELECT_MENUS,
                onClick = onCustomSelectMenusRowClicked,
                trailing = { OrbitSwitch(checked = state.customSelectMenus) }
            )
            SettingsRow(
                BrowserSettings.CUSTOM_DATE_TIME_PICKERS,
                onClick = onCustomDateTimePickersRowClicked,
                trailing = { OrbitSwitch(checked = state.customDateTimePickers) }
            )
            SettingsRow(
                BrowserSettings.CUSTOM_COLOR_PICKER,
                onClick = onCustomColorPickerRowClicked,
                trailing = { OrbitSwitch(checked = state.customColorPicker) }
            )
            SettingsRow(
                BrowserSettings.CUSTOM_JS_DIALOGS,
                onClick = onCustomJsDialogsRowClicked,
                trailing = { OrbitSwitch(checked = state.customJsDialogs) }
            )
            SettingsRow(
                BrowserSettings.CUSTOM_HTTP_AUTH,
                onClick = onCustomHttpAuthRowClicked,
                trailing = { OrbitSwitch(checked = state.customHttpAuth) }
            )
            SettingsRow(
                BrowserSettings.CUSTOM_SSL_WARNINGS,
                onClick = onCustomSslWarningsRowClicked,
                trailing = { OrbitSwitch(checked = state.customSslWarnings) }
            )
        }
    }
}

@Composable
private fun engineSummaryText(engine: String): String {
    val context = LocalContext.current
    BuiltInSearchEngine.of(engine)?.let { return stringResource(it.titleRes) }
    return customSearchEngineFor(PreferenceManager.getDefaultSharedPreferences(context), engine)?.name
        ?: stringResource(BuiltInSearchEngine.DEFAULT.titleRes)
}

@Composable
private fun deleteInactiveTabsSummaryText(value: String): String = when (value) {
    InactiveTabsPolicy.AFTER_1_DAY -> stringResource(R.string.delete_inactive_tabs_summary_1_day)
    InactiveTabsPolicy.AFTER_1_WEEK -> stringResource(R.string.delete_inactive_tabs_summary_1_week)
    InactiveTabsPolicy.AFTER_1_MONTH -> stringResource(R.string.delete_inactive_tabs_summary_1_month)
    else -> stringResource(R.string.delete_inactive_tabs_summary_never)
}
