package ai.exelyn.orbit.settings.browser

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.preference.PreferenceManager
import ai.exelyn.orbit.settings.SettingsActivity
import ai.exelyn.orbit.settings.common.SettingsScreenScaffold

@Composable
fun SuggestionsSettingsPane(activity: SettingsActivity) {
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(activity) }
    SettingsScreenScaffold {
        SuggestionSettingsSection()
    }
}
