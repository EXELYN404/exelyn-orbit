package ai.exelyn.orbit.userscripts
import ai.exelyn.orbit.ui.OrbitDropdownMenu
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Update

import ai.exelyn.orbit.R

import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import ai.exelyn.orbit.ui.listscreen.ListMenuItem
import ai.exelyn.orbit.ui.theme.LocalOrbitColors
import androidx.compose.material.icons.Icons

@Composable
fun UserScriptActionsMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onCheckUpdateActive: () -> Unit,
    onCheckUpdateAll: () -> Unit,
    onForceUpdateActive: () -> Unit,
    onForceUpdateAll: () -> Unit
) {
    val colors = LocalOrbitColors.current
    OrbitDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss
    ) {
        ListMenuItem(Icons.Filled.Update, stringResource(R.string.user_scripts_check_update_active), false) { onDismiss(); onCheckUpdateActive() }
        ListMenuItem(Icons.Filled.Update, stringResource(R.string.user_scripts_check_update_all), false) { onDismiss(); onCheckUpdateAll() }
        HorizontalDivider(color = colors.divider)
        ListMenuItem(Icons.Filled.RestartAlt, stringResource(R.string.user_scripts_force_update_active), false) { onDismiss(); onForceUpdateActive() }
        ListMenuItem(Icons.Filled.RestartAlt, stringResource(R.string.user_scripts_force_update_all), false) { onDismiss(); onForceUpdateAll() }
    }
}

@Composable
fun UserScriptItemOptionsMenu(
    expanded: Boolean,
    isLocal: Boolean,
    onDismiss: () -> Unit,
    onCheckUpdate: () -> Unit,
    onForceUpdate: () -> Unit,
    onRemove: () -> Unit,
    onCopyName: () -> Unit,
    onCopyLink: () -> Unit,
    onShareLink: () -> Unit
) {
    val colors = LocalOrbitColors.current
    OrbitDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss
    ) {
        if (!isLocal) {
            ListMenuItem(Icons.Filled.Update, stringResource(R.string.filter_list_menu_check_update), false) { onDismiss(); onCheckUpdate() }
            ListMenuItem(Icons.Filled.RestartAlt, stringResource(R.string.filter_list_menu_force_update), false) { onDismiss(); onForceUpdate() }
            HorizontalDivider(color = colors.divider)
        }
        ListMenuItem(Icons.Filled.Delete, stringResource(R.string.filter_list_menu_remove), false) { onDismiss(); onRemove() }
        HorizontalDivider(color = colors.divider)
        ListMenuItem(Icons.Filled.ContentCopy, stringResource(R.string.filter_list_menu_copy_name), false) { onDismiss(); onCopyName() }
        if (!isLocal) {
            ListMenuItem(Icons.Filled.ContentCopy, stringResource(R.string.user_scripts_menu_copy_link), false) { onDismiss(); onCopyLink() }
            ListMenuItem(Icons.Filled.Share, stringResource(R.string.user_scripts_menu_share_link), false) { onDismiss(); onShareLink() }
        }
    }
}
