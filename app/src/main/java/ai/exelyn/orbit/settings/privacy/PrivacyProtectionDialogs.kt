package ai.exelyn.orbit.settings.privacy

import ai.exelyn.orbit.ui.OrbitDialogButton
import ai.exelyn.orbit.ui.OrbitDialogFooter
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.exelyn.orbit.R
import ai.exelyn.orbit.privacy.PrivacyPrefs
import ai.exelyn.orbit.settings.common.SettingsPickerOptionBottomSpacing
import ai.exelyn.orbit.settings.common.SettingsPickerOptionContentPadding
import ai.exelyn.orbit.ui.SelectableCard
import ai.exelyn.orbit.ui.OrbitCheckbox
import ai.exelyn.orbit.ui.OrbitDialog
import ai.exelyn.orbit.ui.OrbitRadioButton
import ai.exelyn.orbit.ui.theme.LocalOrbitColors

internal fun appLockTimeoutLabel(seconds: Int): Int = when (seconds) {
    0 -> R.string.app_lock_timeout_immediately
    300 -> R.string.app_lock_timeout_5_minutes
    900 -> R.string.app_lock_timeout_15_minutes
    else -> R.string.app_lock_timeout_1_minute
}

internal fun clipboardClearLabel(seconds: Int): Int = when (seconds) {
    30 -> R.string.clipboard_clear_30_seconds
    60 -> R.string.clipboard_clear_1_minute
    300 -> R.string.clipboard_clear_5_minutes
    else -> R.string.clipboard_clear_off
}

@Composable
internal fun PrivacyChoiceDialog(
    title: String,
    values: List<Int>,
    labelFor: (Int) -> Int,
    current: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalOrbitColors.current
    var selected by remember(current) { mutableStateOf(current) }

    OrbitDialog(
        title = title,
        onDismiss = onDismiss,
        footer = {
            OrbitDialogFooter {
                OrbitDialogButton(stringResource(R.string.action_cancel), onClick = onDismiss)
                OrbitDialogButton(stringResource(R.string.action_ok)) { onConfirm(selected) }
            }
        }
    ) {
        values.forEach { value ->
            val sel = selected == value
            SelectableCard(
                selected = sel, onClick = { selected = value },
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = SettingsPickerOptionContentPadding, bottomSpacing = SettingsPickerOptionBottomSpacing
            ) {
                OrbitRadioButton(selected = sel)
                Text(
                    stringResource(labelFor(value)),
                    color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(start = 12.dp)
                )
            }
        }
    }
}

@Composable
internal fun ClearOnExitDialog(
    history: Boolean,
    cookies: Boolean,
    cache: Boolean,
    tabs: Boolean,
    onConfirm: (history: Boolean, cookies: Boolean, cache: Boolean, tabs: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var historyChecked by remember(history) { mutableStateOf(history) }
    var cookiesChecked by remember(cookies) { mutableStateOf(cookies) }
    var cacheChecked by remember(cache) { mutableStateOf(cache) }
    var tabsChecked by remember(tabs) { mutableStateOf(tabs) }

    OrbitDialog(
        title = stringResource(R.string.clear_on_exit_items_title),
        onDismiss = onDismiss,
        footer = {
            OrbitDialogFooter {
                OrbitDialogButton(stringResource(R.string.action_cancel), onClick = onDismiss)
                OrbitDialogButton(stringResource(R.string.action_ok)) { onConfirm(historyChecked, cookiesChecked, cacheChecked, tabsChecked) }
            }
        }
    ) {
        CheckOption(R.string.clear_on_exit_history, historyChecked) { historyChecked = it }
        CheckOption(R.string.clear_on_exit_cookies, cookiesChecked) { cookiesChecked = it }
        CheckOption(R.string.clear_on_exit_cache, cacheChecked) { cacheChecked = it }
        CheckOption(R.string.clear_on_exit_tabs, tabsChecked) { tabsChecked = it }
    }
}

@Composable
private fun CheckOption(label: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    val colors = LocalOrbitColors.current
    SelectableCard(
        selected = checked, onClick = { onChange(!checked) },
        cardBackground = colors.surfaceVariant, primary = colors.primary,
        contentPadding = SettingsPickerOptionContentPadding, bottomSpacing = SettingsPickerOptionBottomSpacing
    ) {
        OrbitCheckbox(checked = checked, onCheckedChange = onChange)
        Text(
            stringResource(label),
            color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(start = 12.dp)
        )
    }
}

internal val AppLockTimeoutValues get() = PrivacyPrefs.appLockTimeouts
internal val ClipboardClearValues get() = PrivacyPrefs.clipboardDelays
