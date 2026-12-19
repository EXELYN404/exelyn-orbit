package ai.exelyn.orbit.settings.privacy
import ai.exelyn.orbit.settings.common.SettingsGroup

import ai.exelyn.orbit.ui.OrbitSwitch
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import ai.exelyn.orbit.R
import ai.exelyn.orbit.settings.common.RowDivider
import ai.exelyn.orbit.settings.common.SettingsRow
import ai.exelyn.orbit.settings.common.SettingsScreenScaffold
import ai.exelyn.orbit.ui.theme.LocalOrbitColors

@Composable
fun PrivacySettingsScreen(
    state: PrivacySettingsUiState,
    onBlockThirdPartyCookiesClick: () -> Unit,
    onCustomUserAgentClick: () -> Unit,
    onHttpsOnlyClick: () -> Unit,
    onDoNotTrackClick: () -> Unit,
    onStripTrackingParamsClick: () -> Unit,
    onGlobalPrivacyControlClick: () -> Unit,
    onWebRtcProtectionClick: () -> Unit,
    onClearOnExitClick: () -> Unit,
    onClearOnExitConfirmed: (history: Boolean, cookies: Boolean, cache: Boolean, tabs: Boolean) -> Unit,
    onAppLockClick: () -> Unit,
    onAppLockTimeoutConfirmed: (Int) -> Unit,
    onScreenshotBlockingClick: () -> Unit,
    onIncognitoKeyboardClick: () -> Unit,
    onClipboardClearConfirmed: (Int) -> Unit,
    onAutofillClick: () -> Unit,
    onAutofillServiceClick: () -> Unit,
    onHistoryClick: () -> Unit,
    onDeleteBrowsingDataClick: () -> Unit
) {
    val colors = LocalOrbitColors.current
    val historyLabel = stringResource(R.string.clear_on_exit_history)
    val cookiesLabel = stringResource(R.string.clear_on_exit_cookies)
    val cacheLabel = stringResource(R.string.clear_on_exit_cache)
    val tabsLabel = stringResource(R.string.clear_on_exit_tabs)
    val nothingLabel = stringResource(R.string.clear_on_exit_none)

    SettingsScreenScaffold {

        SettingsGroup(PrivacySettings.PRIVACY) {
            SettingsRow(
                PrivacySettings.BLOCK_THIRD_PARTY_COOKIES,
                onClick = onBlockThirdPartyCookiesClick,
                trailing = { OrbitSwitch(checked = state.blockThirdPartyCookies) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                PrivacySettings.CUSTOM_USER_AGENT,
                onClick = onCustomUserAgentClick,
                trailing = { OrbitSwitch(checked = state.customUserAgent) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                PrivacySettings.HTTPS_ONLY,
                onClick = onHttpsOnlyClick,
                trailing = { OrbitSwitch(checked = state.httpsOnly) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                PrivacySettings.DO_NOT_TRACK,
                onClick = onDoNotTrackClick,
                trailing = { OrbitSwitch(checked = state.doNotTrack) }
            )
        }

        SettingsGroup(PrivacySettings.TRACKING) {
            SettingsRow(
                PrivacySettings.STRIP_TRACKING_PARAMS,
                onClick = onStripTrackingParamsClick,
                trailing = { OrbitSwitch(checked = state.stripTrackingParams) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                PrivacySettings.GLOBAL_PRIVACY_CONTROL,
                onClick = onGlobalPrivacyControlClick,
                trailing = { OrbitSwitch(checked = state.globalPrivacyControl) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                PrivacySettings.WEBRTC_PROTECTION,
                onClick = onWebRtcProtectionClick,
                trailing = { OrbitSwitch(checked = state.webRtcProtection) }
            )
        }

        SettingsGroup(PrivacySettings.DEVICE) {
            SettingsRow(
                PrivacySettings.APP_LOCK,
                onClick = onAppLockClick,
                trailing = { OrbitSwitch(checked = state.appLock) }
            )
            if (state.appLock) {
                RowDivider(colors.divider)
                SettingsRow(
                    PrivacySettings.APP_LOCK_TIMEOUT,
                    onClick = { state.appLockTimeoutDialogOpen = true },
                    summary = stringResource(appLockTimeoutLabel(state.appLockTimeout))
                )
            }
            RowDivider(colors.divider)
            SettingsRow(
                PrivacySettings.SCREENSHOT_BLOCKING,
                onClick = onScreenshotBlockingClick,
                trailing = { OrbitSwitch(checked = state.screenshotBlocking) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                PrivacySettings.INCOGNITO_KEYBOARD,
                onClick = onIncognitoKeyboardClick,
                trailing = { OrbitSwitch(checked = state.incognitoKeyboard) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                PrivacySettings.CLIPBOARD_CLEAR,
                onClick = { state.clipboardDialogOpen = true },
                summary = stringResource(clipboardClearLabel(state.clipboardClearSeconds))
            )
            RowDivider(colors.divider)
            SettingsRow(
                PrivacySettings.CLEAR_ON_EXIT,
                onClick = onClearOnExitClick,
                trailing = { OrbitSwitch(checked = state.clearOnExit) }
            )
            if (state.clearOnExit) {
                RowDivider(colors.divider)
                SettingsRow(
                    PrivacySettings.CLEAR_ON_EXIT_ITEMS,
                    onClick = { state.clearOnExitDialogOpen = true },
                    summary = listOfNotNull(
                        historyLabel.takeIf { state.clearHistory },
                        cookiesLabel.takeIf { state.clearCookies },
                        cacheLabel.takeIf { state.clearCache },
                        tabsLabel.takeIf { state.clearTabs }
                    ).joinToString(", ").ifEmpty { nothingLabel }
                )
            }
        }

        if (state.autofillSupported) {
            SettingsGroup(PrivacySettings.AUTOFILL_SECTION) {
                SettingsRow(
                    PrivacySettings.AUTOFILL,
                    onClick = onAutofillClick,
                    trailing = { OrbitSwitch(checked = state.autofillEnabled) }
                )
                RowDivider(colors.divider)
                SettingsRow(
                    PrivacySettings.AUTOFILL_SERVICE,
                    onClick = onAutofillServiceClick,
                    summary = stringResource(
                        if (state.autofillServiceActive) R.string.autofill_service_summary_active else R.string.autofill_service_summary_none
                    )
                )
            }
        }

        SettingsGroup(PrivacySettings.HISTORY_SECTION) {
            SettingsRow(PrivacySettings.HISTORY, onClick = onHistoryClick)
            RowDivider(colors.divider)
            SettingsRow(PrivacySettings.DELETE_DATA, onClick = onDeleteBrowsingDataClick)
        }
    }

    if (state.appLockTimeoutDialogOpen) {
        PrivacyChoiceDialog(
            title = stringResource(R.string.app_lock_timeout_title),
            values = AppLockTimeoutValues,
            labelFor = ::appLockTimeoutLabel,
            current = state.appLockTimeout,
            onConfirm = onAppLockTimeoutConfirmed,
            onDismiss = { state.appLockTimeoutDialogOpen = false }
        )
    }
    if (state.clipboardDialogOpen) {
        PrivacyChoiceDialog(
            title = stringResource(R.string.clipboard_clear_title),
            values = ClipboardClearValues,
            labelFor = ::clipboardClearLabel,
            current = state.clipboardClearSeconds,
            onConfirm = onClipboardClearConfirmed,
            onDismiss = { state.clipboardDialogOpen = false }
        )
    }
    if (state.clearOnExitDialogOpen) {
        ClearOnExitDialog(
            history = state.clearHistory,
            cookies = state.clearCookies,
            cache = state.clearCache,
            tabs = state.clearTabs,
            onConfirm = onClearOnExitConfirmed,
            onDismiss = { state.clearOnExitDialogOpen = false }
        )
    }
}
