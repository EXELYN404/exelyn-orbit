package ai.exelyn.orbit.blocker.additional

import android.os.Bundle
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.preference.PreferenceManager
import ai.exelyn.orbit.R
import ai.exelyn.orbit.base.OrbitActivity
import ai.exelyn.orbit.blocker.WebsiteBlocker
import ai.exelyn.orbit.blocker.WebsiteBlockerGuardHost
import ai.exelyn.orbit.parental.ParentalGateRequest
import ai.exelyn.orbit.ui.listscreen.ConfirmDialogConfig
import ai.exelyn.orbit.ui.listscreen.ConfirmDialogHost
import ai.exelyn.orbit.ui.rememberMaxContentWidth
import ai.exelyn.orbit.ui.theme.OrbitComposeTheme
import ai.exelyn.orbit.util.get

class AdditionalWebsitesActivity : OrbitActivity() {

    private lateinit var db: AdditionalWebsitesDatabase
    private lateinit var uiState: AdditionalWebsitesUiState
    private var deleteConfirm by mutableStateOf<ConfirmDialogConfig?>(null)
    private var guardRequest by mutableStateOf<ParentalGateRequest?>(null)

    private fun reload() {
        uiState.rules = db.getAll()
    }

    private fun isProtectionActive(): Boolean =
        PreferenceManager.getDefaultSharedPreferences(this)[WebsiteBlocker.ENABLED] &&
            AdditionalWebsitesState.isEnabled(this)

    private fun setAdditionalEnabled(enabled: Boolean) {
        uiState.isEnabled = enabled
        AdditionalWebsitesState.setEnabled(this, enabled)
    }

    private fun requestToggleEnabled(enabled: Boolean) {
        if (enabled || !isProtectionActive()) {
            setAdditionalEnabled(enabled)
            return
        }
        guardRequest = ParentalGateRequest(
            title = getString(R.string.website_blocker_guard_additional_disable_title),
            message = getString(R.string.website_blocker_guard_additional_disable_message),
            positiveLabel = getString(R.string.website_blocker_guard_turn_off_action),
            onConfirm = { setAdditionalEnabled(false) }
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        onBackPressedDispatcher.addCallback(this) {
            when {
                uiState.isSearchMode -> { uiState.isSearchMode = false; uiState.searchQuery = "" }
                uiState.isInSelectionMode -> uiState.exitSelectionMode()
                else -> { isEnabled = false; onBackPressedDispatcher.onBackPressed() }
            }
        }

        db = AdditionalWebsitesDatabase(this)

        uiState = AdditionalWebsitesUiState()
        uiState.isEnabled = AdditionalWebsitesState.isEnabled(this)
        reload()

        setContent {
            OrbitComposeTheme {
                val maxContentWidth = rememberMaxContentWidth(this)
                Box {
                    AdditionalWebsitesScreen(
                        state = uiState,
                        maxContentWidth = maxContentWidth,
                        onExit = { finish() },
                        onToggleEnabled = { enabled -> requestToggleEnabled(enabled) },
                        onAddHosts = { hosts ->
                            db.addAll(hosts)
                            reload()
                        },
                        onDeleteSelected = { showDeleteSelectedConfirm() }
                    )

                    ConfirmDialogHost(deleteConfirm) { deleteConfirm = null }
                    WebsiteBlockerGuardHost(guardRequest) { guardRequest = null }
                }
            }
        }
    }

    private fun showDeleteSelectedConfirm() {
        val ids = uiState.selectedKeys
        if (ids.isEmpty()) return
        if (isProtectionActive()) {
            guardRequest = ParentalGateRequest(
                title = getString(R.string.website_blocker_guard_additional_delete_title),
                message = getString(R.string.website_blocker_guard_additional_delete_message, ids.size),
                positiveLabel = getString(R.string.history_delete_selected),
                onConfirm = {
                    db.removeAll(ids)
                    uiState.exitSelectionMode()
                    reload()
                }
            )
            return
        }
        deleteConfirm = ConfirmDialogConfig(
            title = getString(R.string.additional_websites_delete_confirm_title),
            message = getString(R.string.additional_websites_delete_confirm_message, ids.size),
            negativeLabel = getString(R.string.action_cancel),
            positiveLabel = getString(R.string.history_delete_selected),
            onPositive = {
                db.removeAll(ids)
                uiState.exitSelectionMode()
                reload()
            }
        )
    }
}
