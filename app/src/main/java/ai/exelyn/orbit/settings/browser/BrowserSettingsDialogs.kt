package ai.exelyn.orbit.settings.browser
import ai.exelyn.orbit.ui.OrbitDialogButton
import ai.exelyn.orbit.ui.OrbitDialogFooter
import ai.exelyn.orbit.browser.BuiltInSearchEngine
import ai.exelyn.orbit.browser.home.HOMEPAGE_SEARCH_ENGINE
import ai.exelyn.orbit.tabs.InactiveTabsPolicy
import ai.exelyn.orbit.browser.home.HOMEPAGE_CLINT
import ai.exelyn.orbit.browser.home.HOMEPAGE_CUSTOM
import ai.exelyn.orbit.browser.home.normalizeCustomHomepageUrl
import ai.exelyn.orbit.ui.OrbitOutlinedTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import ai.exelyn.orbit.browser.home.HOMEPAGE_DESIGN_CUSTOM_GRADIENT
import ai.exelyn.orbit.browser.home.HOMEPAGE_DESIGN_GRADIENT
import ai.exelyn.orbit.browser.home.HOMEPAGE_DESIGN_SOLID
import ai.exelyn.orbit.browser.home.HOMEPAGE_DESIGN_IMAGE
import ai.exelyn.orbit.browser.home.HOMEPAGE_DESIGN_PLAIN

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import ai.exelyn.orbit.ui.OrbitRadioButton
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
import ai.exelyn.orbit.ui.OrbitDialog
import ai.exelyn.orbit.settings.common.SettingsPickerOptionBottomSpacing
import ai.exelyn.orbit.settings.common.SettingsPickerOptionContentPadding
import ai.exelyn.orbit.ui.DefaultChip
import ai.exelyn.orbit.ui.SelectableCard
import ai.exelyn.orbit.ui.theme.LocalOrbitColors
import androidx.compose.ui.platform.LocalContext
import androidx.preference.PreferenceManager
import ai.exelyn.orbit.browser.CustomSearchEngine
import ai.exelyn.orbit.browser.DefaultSearchEngine
import ai.exelyn.orbit.browser.DefaultSearchSuggestionsApi
import ai.exelyn.orbit.browser.SameAsNormalMode
import ai.exelyn.orbit.browser.customSearchEngines
import ai.exelyn.orbit.browser.removeCustomSearchEngineRole
import ai.exelyn.orbit.browser.saveCustomSearchEngine
import ai.exelyn.orbit.browser.video.VideoButton
import ai.exelyn.orbit.browser.video.VideoPlayerSettings
import ai.exelyn.orbit.ui.OrbitCheckbox

@Composable
private fun SameAsNormalOption(selected: Boolean, descRes: Int, onClick: () -> Unit) {
    val colors = LocalOrbitColors.current
    SelectableCard(
        selected = selected, onClick = onClick,
        cardBackground = colors.surfaceVariant, primary = colors.primary,
        contentPadding = SettingsPickerOptionContentPadding, bottomSpacing = SettingsPickerOptionBottomSpacing
    ) {
        OrbitRadioButton(selected = selected)
        Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
            Text(stringResource(R.string.search_same_as_normal), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(stringResource(descRes), color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
        }
        DefaultChip(stringResource(R.string.default_label), colors.primary)
    }
}

@Composable
fun SearchEngineDialog(
    current: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    titleRes: Int = R.string.choose_search_engine,
    showSameAsNormal: Boolean = false
) {
    val colors = LocalOrbitColors.current
    var selected by remember(current) { mutableStateOf(current) }
    val context = LocalContext.current
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(context) }
    var customEngines by remember { mutableStateOf(customSearchEngines(prefs)) }
    var editorTarget by remember { mutableStateOf<CustomSearchEngine?>(null) }
    var customEditorOpen by remember { mutableStateOf(false) }
    val fallback = if (showSameAsNormal) SameAsNormalMode else DefaultSearchEngine

    if (customEditorOpen) {
        CustomEngineEditorDialog(
            initial = editorTarget,
            forSuggestions = false,
            onSave = { engine ->
                saveCustomSearchEngine(prefs, engine)
                customEngines = customSearchEngines(prefs)
                selected = engine.key
                customEditorOpen = false
            },
            onDismiss = { customEditorOpen = false }
        )
    }

    OrbitDialog(
        title = stringResource(titleRes),
        onDismiss = onDismiss,
        footer = {
            OrbitDialogFooter {
                OrbitDialogButton(stringResource(R.string.action_cancel), onClick = onDismiss)
                OrbitDialogButton(stringResource(R.string.action_ok)) { onConfirm(selected) }
            }
        }
    ) {
        if (showSameAsNormal) {
            SameAsNormalOption(
                selected = selected == SameAsNormalMode,
                descRes = R.string.search_engine_same_as_normal_desc,
                onClick = { selected = SameAsNormalMode }
            )
        }
        BuiltInSearchEngine.entries.forEach { option ->
            val sel = selected == option.key
            SelectableCard(
                selected = sel, onClick = { selected = option.key },
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = SettingsPickerOptionContentPadding, bottomSpacing = SettingsPickerOptionBottomSpacing
            ) {
                OrbitRadioButton(selected = sel)
                Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                    Text(stringResource(option.titleRes), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Text(stringResource(option.descRes), color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                }
                if (option.isDefault && !showSameAsNormal) DefaultChip(stringResource(R.string.default_label), colors.primary)
            }
        }
        CustomEngineOptions(
            engines = customEngines.filter { it.hasSearch },
            selected = selected,
            forSuggestions = false,
            onSelect = { selected = it },
            onEdit = { editorTarget = it; customEditorOpen = true },
            onDelete = { engine ->
                removeCustomSearchEngineRole(prefs, engine, suggestions = false)
                customEngines = customSearchEngines(prefs)
                if (selected == engine.key) selected = fallback
            },
            onAdd = { editorTarget = null; customEditorOpen = true }
        )
    }
}

@Composable
fun SearchSuggestionsApiDialog(
    current: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    titleRes: Int = R.string.choose_search_suggestions_api,
    showSameAsNormal: Boolean = false
) {
    val colors = LocalOrbitColors.current
    var selected by remember(current) { mutableStateOf(current) }
    val context = LocalContext.current
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(context) }
    var customEngines by remember { mutableStateOf(customSearchEngines(prefs)) }
    var editorTarget by remember { mutableStateOf<CustomSearchEngine?>(null) }
    var customEditorOpen by remember { mutableStateOf(false) }
    val fallback = if (showSameAsNormal) SameAsNormalMode else DefaultSearchSuggestionsApi

    if (customEditorOpen) {
        CustomEngineEditorDialog(
            initial = editorTarget,
            forSuggestions = true,
            onSave = { engine ->
                saveCustomSearchEngine(prefs, engine)
                customEngines = customSearchEngines(prefs)
                selected = engine.key
                customEditorOpen = false
            },
            onDismiss = { customEditorOpen = false }
        )
    }

    OrbitDialog(
        title = stringResource(titleRes),
        onDismiss = onDismiss,
        footer = {
            OrbitDialogFooter {
                OrbitDialogButton(stringResource(R.string.action_cancel), onClick = onDismiss)
                OrbitDialogButton(stringResource(R.string.action_ok)) { onConfirm(selected) }
            }
        }
    ) {
        if (showSameAsNormal) {
            SameAsNormalOption(
                selected = selected == SameAsNormalMode,
                descRes = R.string.suggestions_api_same_as_normal_desc,
                onClick = { selected = SameAsNormalMode }
            )
        }
        data class SuggestionsApiOption(val key: String, val titleRes: Int, val descRes: Int, val showDefault: Boolean)
        listOf(
            SuggestionsApiOption("duckduckgo", R.string.engine_duckduckgo, R.string.suggestions_api_duckduckgo_desc, true),
            SuggestionsApiOption("google", R.string.engine_google, R.string.suggestions_api_google_desc, false),
            SuggestionsApiOption("off", R.string.suggestions_api_off, R.string.suggestions_api_off_desc, false)
        ).forEach { option ->
            val sel = selected == option.key
            SelectableCard(
                selected = sel, onClick = { selected = option.key },
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = SettingsPickerOptionContentPadding, bottomSpacing = SettingsPickerOptionBottomSpacing
            ) {
                OrbitRadioButton(selected = sel)
                Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                    Text(stringResource(option.titleRes), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Text(stringResource(option.descRes), color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                }
                if (option.showDefault && !showSameAsNormal) DefaultChip(stringResource(R.string.default_label), colors.primary)
            }
        }
        CustomEngineOptions(
            engines = customEngines.filter { it.hasSuggestions },
            selected = selected,
            forSuggestions = true,
            onSelect = { selected = it },
            onEdit = { editorTarget = it; customEditorOpen = true },
            onDelete = { engine ->
                removeCustomSearchEngineRole(prefs, engine, suggestions = true)
                customEngines = customSearchEngines(prefs)
                if (selected == engine.key) selected = fallback
            },
            onAdd = { editorTarget = null; customEditorOpen = true }
        )
    }
}

@Composable
fun HomepageDialog(
    current: String,
    currentCustomUrl: String,
    onConfirm: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalOrbitColors.current
    var selected by remember(current) { mutableStateOf(current) }
    var customUrl by remember(currentCustomUrl) { mutableStateOf(currentCustomUrl) }
    var customUrlError by remember { mutableStateOf(false) }

    OrbitDialog(
        title = stringResource(R.string.choose_homepage),
        onDismiss = onDismiss,
        footer = {
            OrbitDialogFooter {
                OrbitDialogButton(stringResource(R.string.action_cancel), onClick = onDismiss)
                OrbitDialogButton(stringResource(R.string.action_ok)) {
                    if (selected == HOMEPAGE_CUSTOM) {
                        val normalized = normalizeCustomHomepageUrl(customUrl)
                        if (normalized == null) customUrlError = true else onConfirm(selected, normalized)
                    } else {
                        onConfirm(selected, currentCustomUrl)
                    }
                }
            }
        }
    ) {
        data class HomepageOption(val key: String, val titleRes: Int, val descRes: Int, val showDefault: Boolean)
        listOf(
            HomepageOption(HOMEPAGE_CLINT, R.string.homepage_orbit, R.string.homepage_orbit_desc, true),
            HomepageOption(HOMEPAGE_SEARCH_ENGINE, R.string.homepage_search_engine, R.string.homepage_search_engine_desc, false),
            HomepageOption(HOMEPAGE_CUSTOM, R.string.homepage_custom, R.string.homepage_custom_desc, false)
        ).forEach { option ->
            val sel = selected == option.key
            SelectableCard(
                selected = sel, onClick = { selected = option.key },
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = SettingsPickerOptionContentPadding, bottomSpacing = SettingsPickerOptionBottomSpacing
            ) {
                OrbitRadioButton(selected = sel)
                Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                    Text(stringResource(option.titleRes), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Text(stringResource(option.descRes), color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                }
                if (option.showDefault) DefaultChip(stringResource(R.string.default_label), colors.primary)
            }
            if (option.key == HOMEPAGE_CUSTOM && sel) {
                OrbitOutlinedTextField(
                    value = customUrl,
                    onValueChange = { customUrl = it; customUrlError = false },
                    label = { Text(stringResource(R.string.homepage_custom_url_hint)) },
                    singleLine = true,
                    isError = customUrlError,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                    supportingText = {
                        Text(
                            stringResource(if (customUrlError) R.string.homepage_custom_url_error else R.string.homepage_custom_url_helper),
                            color = if (customUrlError) colors.colorError else colors.secondaryText,
                            fontSize = 12.sp
                        )
                    },
                    modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 8.dp)
                )
            }
        }
    }
}

@Composable
fun VideoSkipDialog(
    current: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalOrbitColors.current
    var selected by remember(current) { mutableStateOf(current) }

    OrbitDialog(
        title = stringResource(R.string.video_player_skip_title),
        onDismiss = onDismiss,
        footer = {
            OrbitDialogFooter {
                OrbitDialogButton(stringResource(R.string.action_cancel), onClick = onDismiss)
                OrbitDialogButton(stringResource(R.string.action_ok)) { onConfirm(selected) }
            }
        }
    ) {
        VideoPlayerSettings.SKIP_OPTIONS.forEach { seconds ->
            val sel = selected == seconds
            SelectableCard(
                selected = sel, onClick = { selected = seconds },
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = SettingsPickerOptionContentPadding, bottomSpacing = SettingsPickerOptionBottomSpacing
            ) {
                OrbitRadioButton(selected = sel)
                Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                    Text(stringResource(R.string.video_player_skip_value, seconds), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                }
                if (seconds == VideoPlayerSettings.DEFAULT_SKIP_SECONDS) DefaultChip(stringResource(R.string.default_label), colors.primary)
            }
        }
    }
}

@Composable
fun VideoButtonsDialog(
    current: Set<String>,
    onConfirm: (Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalOrbitColors.current
    var selected by remember(current) { mutableStateOf(current) }

    OrbitDialog(
        title = stringResource(R.string.video_player_buttons_title),
        onDismiss = onDismiss,
        footer = {
            OrbitDialogFooter {
                OrbitDialogButton(stringResource(R.string.action_cancel), onClick = onDismiss)
                OrbitDialogButton(stringResource(R.string.action_ok)) { onConfirm(selected) }
            }
        }
    ) {
        VideoButton.entries.forEach { button ->
            val shown = button.key !in selected
            val toggle = { selected = if (shown) selected + button.key else selected - button.key }
            SelectableCard(
                selected = shown, onClick = toggle,
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = SettingsPickerOptionContentPadding, bottomSpacing = SettingsPickerOptionBottomSpacing
            ) {
                OrbitCheckbox(checked = shown, onCheckedChange = { toggle() })
                Text(stringResource(button.label), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f).padding(start = 12.dp, end = 8.dp))
            }
        }
    }
}

@Composable
fun VideoChoiceDialog(
    title: String,
    options: List<Pair<String, String>>,
    defaultKey: String,
    current: String,
    onConfirm: (String) -> Unit,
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
        options.forEach { (key, label) ->
            val sel = selected == key
            SelectableCard(
                selected = sel, onClick = { selected = key },
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = SettingsPickerOptionContentPadding, bottomSpacing = SettingsPickerOptionBottomSpacing
            ) {
                OrbitRadioButton(selected = sel)
                Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                    Text(label, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                }
                if (key == defaultKey) DefaultChip(stringResource(R.string.default_label), colors.primary)
            }
        }
    }
}

@Composable
fun InactiveTabsDialog(
    current: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalOrbitColors.current
    var selected by remember(current) { mutableStateOf(current) }

    OrbitDialog(
        title = stringResource(R.string.delete_inactive_tabs_title),
        onDismiss = onDismiss,
        footer = {
            OrbitDialogFooter {
                OrbitDialogButton(stringResource(R.string.action_cancel), onClick = onDismiss)
                OrbitDialogButton(stringResource(R.string.action_ok)) { onConfirm(selected) }
            }
        }
    ) {
        Text(
            stringResource(R.string.delete_inactive_tabs_dialog_desc),
            color = colors.secondaryText, fontSize = 13.sp,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
        )
        data class InactiveTabsOption(val key: String, val titleRes: Int)
        listOf(
            InactiveTabsOption(InactiveTabsPolicy.NEVER, R.string.delete_inactive_tabs_summary_never),
            InactiveTabsOption(InactiveTabsPolicy.AFTER_1_DAY, R.string.delete_inactive_tabs_summary_1_day),
            InactiveTabsOption(InactiveTabsPolicy.AFTER_1_WEEK, R.string.delete_inactive_tabs_summary_1_week),
            InactiveTabsOption(InactiveTabsPolicy.AFTER_1_MONTH, R.string.delete_inactive_tabs_summary_1_month)
        ).forEach { option ->
            val sel = selected == option.key
            SelectableCard(
                selected = sel, onClick = { selected = option.key },
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = SettingsPickerOptionContentPadding, bottomSpacing = SettingsPickerOptionBottomSpacing
            ) {
                OrbitRadioButton(selected = sel)
                Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                    Text(stringResource(option.titleRes), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                }
                if (option.key == InactiveTabsPolicy.DEFAULT) DefaultChip(stringResource(R.string.default_label), colors.primary)
            }
        }
    }
}

@Composable
fun HomepageDesignDialog(
    current: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalOrbitColors.current
    var selected by remember(current) { mutableStateOf(current) }

    OrbitDialog(
        title = stringResource(R.string.choose_homepage_design),
        onDismiss = onDismiss,
        footer = {
            OrbitDialogFooter {
                OrbitDialogButton(stringResource(R.string.action_cancel), onClick = onDismiss)
                OrbitDialogButton(stringResource(R.string.action_ok)) { onConfirm(selected) }
            }
        }
    ) {
        data class DesignOption(val key: String, val titleRes: Int, val descRes: Int, val showDefault: Boolean)
        listOf(
            DesignOption(HOMEPAGE_DESIGN_PLAIN, R.string.homepage_design_plain, R.string.homepage_design_plain_desc, true),
            DesignOption(HOMEPAGE_DESIGN_GRADIENT, R.string.homepage_design_gradient, R.string.homepage_design_gradient_desc, false),
            DesignOption(HOMEPAGE_DESIGN_SOLID, R.string.homepage_design_solid, R.string.homepage_design_solid_desc, false),
            DesignOption(HOMEPAGE_DESIGN_CUSTOM_GRADIENT, R.string.homepage_design_custom_gradient, R.string.homepage_design_custom_gradient_desc, false),
            DesignOption(HOMEPAGE_DESIGN_IMAGE, R.string.homepage_design_image, R.string.homepage_design_image_desc, false)
        ).forEach { option ->
            val sel = selected == option.key
            SelectableCard(
                selected = sel, onClick = { selected = option.key },
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = SettingsPickerOptionContentPadding, bottomSpacing = SettingsPickerOptionBottomSpacing
            ) {
                OrbitRadioButton(selected = sel)
                Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                    Text(stringResource(option.titleRes), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Text(stringResource(option.descRes), color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                }
                if (option.showDefault) DefaultChip(stringResource(R.string.default_label), colors.primary)
            }
        }
    }
}
