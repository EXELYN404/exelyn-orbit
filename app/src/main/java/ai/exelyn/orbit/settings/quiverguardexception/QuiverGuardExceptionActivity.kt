package ai.exelyn.orbit.settings.quiverguardexception

import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.res.stringResource
import androidx.core.view.WindowCompat
import ai.exelyn.orbit.R
import ai.exelyn.orbit.base.OrbitActivity
import ai.exelyn.orbit.settings.sitepermissions.SitePermissionDatabase
import ai.exelyn.orbit.settings.sitepermissions.SitePermissionManager
import ai.exelyn.orbit.ui.rememberMaxContentWidth
import ai.exelyn.orbit.settings.site.AddSiteDialog
import ai.exelyn.orbit.settings.site.SiteEntry
import ai.exelyn.orbit.settings.site.SiteListDeleteConfirmDialog
import ai.exelyn.orbit.settings.site.SiteListScreen
import ai.exelyn.orbit.settings.site.SiteListUiState
import ai.exelyn.orbit.ui.theme.OrbitComposeTheme
import ai.exelyn.orbit.ui.theme.LocalOrbitColors

class QuiverGuardExceptionActivity : OrbitActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val type = SitePermissionDatabase.TYPE_QUIVER_GUARD_EXCEPTION

        val listState = SiteListUiState()
        fun reload() {
            listState.allItems = SitePermissionManager.getAllByType(this, type).map { SiteEntry(it.first, it.second, it.third) }
        }
        reload()

        setContent {
            OrbitComposeTheme {
                val colors = LocalOrbitColors.current
                val maxContentWidth = rememberMaxContentWidth(this)

                Box {
                    SiteListScreen(
                        state = listState,
                        maxContentWidth = maxContentWidth,
                        title = stringResource(R.string.site_settings_quiver_guard),
                        searchHint = stringResource(R.string.quiver_guard_exception_search_hint),
                        emptyText = stringResource(R.string.quiver_guard_exception_no_saved_sites),
                        stateLabel = { _ -> stringResource(R.string.quiver_guard_exception_state_label) to colors.primary },
                        onExit = { finish() },
                        onAddClick = { listState.addDialogOpen = true },
                        onDeleteClick = { listState.deleteConfirmOpen = true }
                    )

                    if (listState.addDialogOpen) {
                        AddSiteDialog(
                            title = stringResource(R.string.quiver_guard_exception_add_site),
                            showStateChoice = false,
                            onConfirm = { origin, _ ->
                                SitePermissionManager.setState(this@QuiverGuardExceptionActivity, origin, type, SitePermissionDatabase.STATE_ALLOW)
                                reload()
                                listState.addDialogOpen = false
                            },
                            onDismiss = { listState.addDialogOpen = false }
                        )
                    }
                    if (listState.deleteConfirmOpen) {
                        SiteListDeleteConfirmDialog(
                            title = stringResource(R.string.quiver_guard_exception_delete_title),
                            message = stringResource(R.string.quiver_guard_exception_delete_message, listState.selectedKeys.size),
                            onConfirm = {
                                listState.selectedKeys.forEach { origin -> SitePermissionManager.deleteEntry(this@QuiverGuardExceptionActivity, origin, type) }
                                listState.removeSelectedItems()
                                listState.deleteConfirmOpen = false
                                Toast.makeText(this@QuiverGuardExceptionActivity, getString(R.string.quiver_guard_exception_items_deleted), Toast.LENGTH_SHORT).show()
                            },
                            onDismiss = { listState.deleteConfirmOpen = false }
                        )
                    }
                }
            }
        }
    }
}
