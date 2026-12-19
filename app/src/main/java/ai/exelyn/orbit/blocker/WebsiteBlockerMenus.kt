package ai.exelyn.orbit.blocker
import ai.exelyn.orbit.ui.OrbitDropdownMenu
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Update

import ai.exelyn.orbit.R

import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import ai.exelyn.orbit.ui.listscreen.ListMenuItem
import ai.exelyn.orbit.ui.theme.LocalOrbitColors
import androidx.compose.material.icons.Icons

@Composable
fun WebsiteBlockerActionsMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onCheckUpdateActive: () -> Unit,
    onCheckUpdateAll: () -> Unit,
    onForceUpdateActive: () -> Unit,
    onForceUpdateAll: () -> Unit,
    onRecompile: () -> Unit
) {
    val colors = LocalOrbitColors.current
    OrbitDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss
    ) {
        ListMenuItem(Icons.Filled.Update, stringResource(R.string.filter_list_check_update_active), false) { onDismiss(); onCheckUpdateActive() }
        ListMenuItem(Icons.Filled.Update, stringResource(R.string.filter_list_check_update_all), false) { onDismiss(); onCheckUpdateAll() }
        HorizontalDivider(color = colors.divider)
        ListMenuItem(Icons.Filled.RestartAlt, stringResource(R.string.filter_list_force_update_active), false) { onDismiss(); onForceUpdateActive() }
        ListMenuItem(Icons.Filled.RestartAlt, stringResource(R.string.filter_list_force_update_all), false) { onDismiss(); onForceUpdateAll() }
        HorizontalDivider(color = colors.divider)
        ListMenuItem(Icons.Filled.Cached, stringResource(R.string.website_blocker_menu_recompile), false) { onDismiss(); onRecompile() }
    }
}
