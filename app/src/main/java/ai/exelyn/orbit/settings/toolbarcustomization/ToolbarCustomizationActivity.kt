package ai.exelyn.orbit.settings.toolbarcustomization

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.preference.PreferenceManager
import ai.exelyn.orbit.R
import ai.exelyn.orbit.base.OrbitActivity
import ai.exelyn.orbit.browser.toolbar.ToolbarCustomizationStore
import ai.exelyn.orbit.ui.listscreen.ConfirmDialogConfig
import ai.exelyn.orbit.ui.listscreen.ConfirmDialogHost
import ai.exelyn.orbit.ui.rememberMaxContentWidth
import ai.exelyn.orbit.ui.theme.OrbitComposeTheme

class ToolbarCustomizationActivity : OrbitActivity() {

    private lateinit var uiState: ToolbarCustomizationUiState
    private var restartBaseline = Triple(false, false, false)

    private fun restartSettings() = Triple(uiState.compact, uiState.showLabels, uiState.showInBottomPosition)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        uiState = ToolbarCustomizationUiState(ToolbarCustomizationStore.read(prefs))
        restartBaseline = savedInstanceState?.getBooleanArray(STATE_RESTART_BASELINE)
            ?.let { Triple(it[0], it[1], it[2]) } ?: restartSettings()

        setContent {
            OrbitComposeTheme {
                val maxContentWidth = rememberMaxContentWidth(this)
                var confirm by remember { mutableStateOf<ConfirmDialogConfig?>(null) }

                Box {
                    ToolbarCustomizationScreen(
                        state = uiState,
                        prefs = prefs,
                        maxContentWidth = maxContentWidth,
                        onExit = { finish() },
                        onChanged = { ToolbarCustomizationStore.write(prefs, uiState.toLayout()) },
                        onRestartRequired = { revert ->
                            confirm = ConfirmDialogConfig(
                                title = getString(R.string.restart_required_title),
                                message = getString(R.string.restart_required_message),
                                cancelable = false,
                                positiveLabel = getString(R.string.action_later),
                                onPositive = { ToolbarCustomizationStore.write(prefs, uiState.toLayout()) },
                                negativeLabel = getString(R.string.action_cancel),
                                onNegative = revert,
                                neutralLabel = getString(R.string.restart_required_confirm),
                                onNeutral = {
                                    ToolbarCustomizationStore.write(prefs, uiState.toLayout())
                                    restartApp()
                                }
                            )
                        },
                        onResetClick = {
                            confirm = ConfirmDialogConfig(
                                title = getString(R.string.toolbar_customization_reset_confirm_title),
                                message = getString(R.string.toolbar_customization_reset_confirm_message),
                                negativeLabel = getString(R.string.action_cancel),
                                positiveLabel = getString(R.string.menu_customization_reset_action),
                                onPositive = {
                                    ToolbarCustomizationStore.reset(prefs)
                                    uiState.load(ToolbarCustomizationStore.read(prefs))
                                }
                            )
                        }
                    )

                    ConfirmDialogHost(confirm) { confirm = null }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBooleanArray(STATE_RESTART_BASELINE, restartBaseline.toList().toBooleanArray())
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations && restartSettings() != restartBaseline) restartApp()
    }

    private fun restartApp() {
        restartBaseline = restartSettings()
        val restartIntent = packageManager.getLaunchIntentForPackage(packageName) ?: return
        restartIntent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(restartIntent)
    }

    private companion object {
        const val STATE_RESTART_BASELINE = "restart_baseline"
    }
}
